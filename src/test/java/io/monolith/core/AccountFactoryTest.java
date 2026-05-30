package io.monolith.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import io.monolith.core.factories.*;
import io.monolith.core.models.*;

class AccountFactoryTest {

	private UserFactory.CustomerUser alice;

	@Test
	@DisplayName("Stress Test: 100 concurrent account creations for the same user")
	void testConcurrentAccountCreation() throws InterruptedException {
		int numberOfThreads = 100;
		ExecutorService service = Executors.newFixedThreadPool(numberOfThreads);
		CountDownLatch latch = new CountDownLatch(1);
		alice = UserFactory.createCustomer("Alice");

		Set<String> generatedIds = ConcurrentHashMap.newKeySet();

		for (int i = 0; i < numberOfThreads; i++) {
			service.execute(() -> {
				try {
					latch.await();
					SecureResource account = AccountFactory.createBankAccount(alice);
					generatedIds.add(account.getResourceId());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		long start = System.currentTimeMillis();
		latch.countDown();
		service.shutdown();
		service.awaitTermination(10, TimeUnit.SECONDS);
		long end = System.currentTimeMillis();

		assertEquals(numberOfThreads, generatedIds.size(), "Should have 100 UNIQUE account IDs");
		System.out.println("Stress test completed in: " + (end - start) + "ms");
	}

	@Test
	@DisplayName("Multi-Role Access Control Validation")
	void testChaosMonkeyConcurrency() throws InterruptedException {
		int numCustomers = 100;
		int numAdmins = 100;
		int numManagers = 100;
		int numSupport = 100;
		int totalThreads = numCustomers + numAdmins + numManagers + numSupport;

		// Create Alice (Customer) who owns the pre-seeded account
		alice = UserFactory.createCustomer("Alice");

		// Create pre-seeded account BEFORE the chaos starts
		SecureResource preSeededAccount = AccountFactory.createBankAccount(alice);
		String preSeededAccountId = preSeededAccount.getResourceId();

		// Create users of different roles
		ConcurrentLinkedQueue<UserFactory.CustomerUser> customers = new ConcurrentLinkedQueue<>();
		ConcurrentLinkedQueue<UserFactory.AdminUser> admins = new ConcurrentLinkedQueue<>();
		ConcurrentLinkedQueue<UserFactory.ManagerUser> managers = new ConcurrentLinkedQueue<>();
		ConcurrentLinkedQueue<UserFactory.SupportUser> supportStaff = new ConcurrentLinkedQueue<>();

		// Pre-create users before the test starts
		for (int i = 0; i < numCustomers; i++) {
			customers.add(UserFactory.createCustomer("Customer" + i));
		}
		for (int i = 0; i < numAdmins; i++) {
			admins.add(UserFactory.createAdmin("Admin" + i));
		}
		for (int i = 0; i < numManagers; i++) {
			managers.add(UserFactory.createManager("Manager" + i));
		}
		for (int i = 0; i < numSupport; i++) {
			supportStaff.add(UserFactory.createSupport("Support" + i));
		}

		ExecutorService service = Executors.newFixedThreadPool(totalThreads);
		CountDownLatch startPistol = new CountDownLatch(1);
		AtomicInteger successfulReads = new AtomicInteger(0);
		AtomicInteger unauthorizedAttempts = new AtomicInteger(0);

		// 100 Customers try to access Alice's account (SHOULD FAIL - Not owners)
		for (int i = 0; i < numCustomers; i++) {
			service.execute(() -> {
				try {
					startPistol.await();
					Thread.sleep(ThreadLocalRandom.current().nextInt(0, 10));

					UserFactory.CustomerUser customer = customers.poll();
					if (customer != null) {
						// Customers try to access (will fail - not owners)
						var account = ResourceRegistry.getAccount(customer, preSeededAccountId);

						if (account.isEmpty()) {
							unauthorizedAttempts.incrementAndGet();
						} else {
							successfulReads.incrementAndGet();
						}
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		// 100 Admins try to access Alice's pre-seeded account (SHOULD SUCCEED - Admins
		// have universal access)
		for (int i = 0; i < numAdmins; i++) {
			service.execute(() -> {
				try {
					startPistol.await();
					Thread.sleep(ThreadLocalRandom.current().nextInt(0, 10));

					UserFactory.AdminUser admin = admins.poll();
					if (admin != null) {
						// Admins access with their credentials
						var account = ResourceRegistry.getAccount(admin, preSeededAccountId);

						if (account.isPresent()) {
							successfulReads.incrementAndGet();
						} else {
							unauthorizedAttempts.incrementAndGet();
						}
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		// 100 Managers try to access Alice's pre-seeded account (SHOULD FAIL - Not
		// owners)
		for (int i = 0; i < numManagers; i++) {
			service.execute(() -> {
				try {
					startPistol.await();
					Thread.sleep(ThreadLocalRandom.current().nextInt(0, 10));

					UserFactory.ManagerUser manager = managers.poll();
					if (manager != null) {
						// Managers try to access (will fail - not owners)
						var account = ResourceRegistry.getAccount(manager, preSeededAccountId);

						if (account.isEmpty()) {
							unauthorizedAttempts.incrementAndGet();
						} else {
							successfulReads.incrementAndGet();
						}
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		for (int i = 0; i < numSupport; i++) {
			service.execute(() -> {
				try {
					startPistol.await();
					Thread.sleep(ThreadLocalRandom.current().nextInt(0, 10));

					UserFactory.SupportUser support = supportStaff.poll();
					if (support != null) {
						// Support staff try to access (will fail - wrong scope)
						var account = ResourceRegistry.getAccount(support, preSeededAccountId);

						if (account.isEmpty()) {
							unauthorizedAttempts.incrementAndGet();
						} else {
							successfulReads.incrementAndGet();
						}
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		long startTime = System.nanoTime();
		startPistol.countDown();
		service.shutdown();
		service.awaitTermination(20, TimeUnit.SECONDS);
		long endTime = System.nanoTime();

		System.out.println("Execution Time: " + (endTime - startTime) / 1_000_000 + "ms");
		System.out.println("Pre-seeded Account: " + preSeededAccountId + " (Owner: Alice - CUSTOMER)");
		System.out.println("\n--- Test Configuration ---");
		System.out.println("Customers: " + numCustomers + " (NOT owners)");
		System.out.println("Admins: " + numAdmins + " (Universal access)");
		System.out.println("Managers: " + numManagers + " (Must be owner)");
		System.out.println("Support: " + numSupport + " (INTERNAL scope only)");
		System.out.println("\n--- Results ---");
		System.out.println("Successful Reads (ALLOW): " + successfulReads.get());
		System.out.println("Unauthorized Attempts (REFUSE): " + unauthorizedAttempts.get());

		// Only the 100 admins should succeed — customers, managers, and support are all
		// denied
		assertEquals(100, successfulReads.get(),
				"Exactly 100 admins should succeed — all other roles must be denied Alice's PRIVATE account");
		assertEquals(300, unauthorizedAttempts.get(),
				"Exactly 300 unauthorised attempts: 100 customers + 100 managers + 100 support");
	}

	@Test
	@DisplayName("Random Chaos Test: 100 Random Users Creating and Accessing Random Resources")
	void testRandomUserChaos() throws InterruptedException {
		int numUsers = 100;
		int readsPerUser = 5;
		int totalThreads = numUsers + (numUsers * readsPerUser);

		// Create 100 users with random roles
		ConcurrentLinkedQueue<UserFactory.AuthenticatedUser> users = new ConcurrentLinkedQueue<>();
		ConcurrentLinkedQueue<SecureResource> resources = new ConcurrentLinkedQueue<>();

		ThreadLocalRandom random = ThreadLocalRandom.current();

		System.out.println("\n=== CREATING 100 USERS WITH RANDOM ROLES ===");
		for (int i = 0; i < numUsers; i++) {
			int roleChoice = random.nextInt(4);
			UserFactory.AuthenticatedUser user = switch (roleChoice) {
				case 1 -> UserFactory.createAdmin("RandUser" + i);
				case 2 -> UserFactory.createManager("RandUser" + i);
				case 3 -> UserFactory.createSupport("RandUser" + i);
				default -> UserFactory.createCustomer("RandUser" + i);
			};
			users.add(user);
		}

		ExecutorService service = Executors.newFixedThreadPool(totalThreads);
		CountDownLatch creationPistol = new CountDownLatch(1);
		CountDownLatch creationComplete = new CountDownLatch(numUsers);
		CountDownLatch readPistol = new CountDownLatch(1);

		AtomicInteger successfulReads = new AtomicInteger(0);
		AtomicInteger unauthorizedAttempts = new AtomicInteger(0);
		AtomicInteger accountsCreated = new AtomicInteger(0);
		AtomicInteger resourcesCreated = new AtomicInteger(0);

		// Phase 1: Each user creates either an Account or Resource (random choice)
		System.out.println("Phase 1: Users creating private accounts/resources...");
		for (int i = 0; i < numUsers; i++) {
			service.execute(() -> {
				try {
					creationPistol.await();
					UserFactory.AuthenticatedUser user = users.poll();
					if (user != null) {
						// Random choice: create Account or Resource
						boolean createAccount = random.nextBoolean();
						SecureResource resource;

						if (createAccount) {
							resource = AccountFactory.createBankAccount(user);
							accountsCreated.incrementAndGet();
						} else {
							resource = ResourceFactory.createResource("Resource-" + user.data().id(),
									AccessScope.PRIVATE, user);
							resourcesCreated.incrementAndGet();
						}

						resources.add(resource);
						users.add(user); // Put user back for phase 2
					}
					creationComplete.countDown();
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		// Start creation phase
		creationPistol.countDown();
		creationComplete.await(10, TimeUnit.SECONDS);

		// Convert to list for random access
		ConcurrentLinkedQueue<SecureResource> resourceList = new ConcurrentLinkedQueue<>(resources);

		System.out.println("Phase 2: Each user attempts to read 5 random resources...");

		// Phase 2: Each user tries to read 5 random resources
		for (int i = 0; i < numUsers; i++) {
			service.execute(() -> {
				try {
					readPistol.await();
					UserFactory.AuthenticatedUser user = users.poll();
					if (user != null) {
						SecureResource[] resourceArray = resourceList.toArray(new SecureResource[0]);

						// Each user attempts to read 5 random resources
						for (int j = 0; j < readsPerUser && resourceArray.length > 0; j++) {
							int randomIndex = random.nextInt(resourceArray.length);
							SecureResource targetResource = resourceArray[randomIndex];

							// Attempt to access based on resource type
							if (targetResource instanceof Account) {
								var account = ResourceRegistry.getAccount(user, targetResource.getResourceId());

								if (account.isPresent()) {
									successfulReads.incrementAndGet();
								} else {
									unauthorizedAttempts.incrementAndGet();
								}
							} else {
								var resource = ResourceRegistry.getResource(user, targetResource.getResourceId());

								if (resource.isPresent()) {
									successfulReads.incrementAndGet();
								} else {
									unauthorizedAttempts.incrementAndGet();
								}
							}

							// Small delay to spread out attempts
							Thread.sleep(ThreadLocalRandom.current().nextInt(1, 5));
						}
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		long startTime = System.nanoTime();
		readPistol.countDown();
		service.shutdown();
		service.awaitTermination(30, TimeUnit.SECONDS);
		long endTime = System.nanoTime();

		System.out.println("\n=== RANDOM CHAOS TEST RESULTS ===");
		System.out.println("Execution Time: " + (endTime - startTime) / 1_000_000 + "ms");
		System.out.println("\n--- Creation Phase ---");
		System.out.println("Total Users: " + numUsers + " (random roles)");
		System.out.println("Accounts Created: " + accountsCreated.get());
		System.out.println("Resources Created: " + resourcesCreated.get());
		System.out.println("Total Resources: " + (accountsCreated.get() + resourcesCreated.get()));
		System.out.println("\n--- Access Phase ---");
		System.out.println("Read Attempts per User: " + readsPerUser);
		System.out.println("Total Read Attempts: " + (numUsers * readsPerUser));
		System.out.println("Successful Reads (ALLOW): " + successfulReads.get());
		System.out.println("Unauthorized Attempts (REFUSE): " + unauthorizedAttempts.get());
		System.out.println("\n--- Access Rules ---");
		System.out.println("ADMIN: Can read ALL resources");
		System.out.println("CUSTOMER/MANAGER: Can read own PRIVATE resources");
		System.out.println("SUPPORT: Can read INTERNAL scope only (none in this test)");

		// Every read attempt must have produced exactly one outcome (allow or refuse) —
		// no lost events
		assertEquals(numUsers * readsPerUser, successfulReads.get() + unauthorizedAttempts.get(),
				"Every read attempt must be accounted for: total = successfulReads + unauthorizedAttempts");
	}
}
