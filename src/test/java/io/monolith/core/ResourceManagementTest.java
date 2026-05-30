package io.monolith.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import io.monolith.core.factories.*;
import io.monolith.core.models.*;

class ResourceManagementTest {

	private UserFactory.AdminUser admin;
	private UserFactory.CustomerUser customerAlice;
	private UserFactory.SupportUser supportBob;
	private UserFactory.CustomerUser customerCharlie;

	private Resource publicRates;
	private Account aliceAccount;
	private Resource internalManual;

	@BeforeEach
	void setUp() {
		admin = UserFactory.createAdmin("Diana");
		customerAlice = UserFactory.createCustomer("Alice");
		supportBob = UserFactory.createSupport("Bob");
		customerCharlie = UserFactory.createCustomer("Charlie");
		UserFactory.AdminUser system = UserFactory.createAdmin("BankSystem");

		publicRates = ResourceFactory.createResource("ExchangeRates", AccessScope.PUBLIC, system);
		internalManual = ResourceFactory.createResource("InternalManual", AccessScope.INTERNAL, system);
		aliceAccount = AccountFactory.createBankAccount(customerAlice);
	}

	@Test
	@DisplayName("Admin should have universal access (Read/Write) to any resource")
	void testAdminUniversalAccess() {
		assertTrue(admin.getCapability(aliceAccount, Capability.Write.class).isPresent());
		assertTrue(admin.getCapability(internalManual, Capability.Read.class).isPresent());
	}

	@Test
	@DisplayName("Customer should only write to their own resources")
	void testCustomerOwnership() {
		assertTrue(customerAlice.getCapability(aliceAccount, Capability.Write.class).isPresent());
		assertTrue(customerAlice.getCapability(publicRates, Capability.Write.class).isEmpty());
	}

	@Test
	@DisplayName("Support Staff should be restricted to INTERNAL scope")
	void testSupportStaffScope() {
		assertTrue(supportBob.getCapability(internalManual, Capability.Read.class).isPresent());
		assertTrue(supportBob.getCapability(aliceAccount, Capability.Read.class).isEmpty());
	}

	@Test
	@DisplayName("Account access should be denied if not account owner or admin")
	void testAccountAccessControl() {
		assertTrue(customerCharlie.getCapability(aliceAccount, Capability.Read.class).isEmpty());
		assertTrue(customerCharlie.getCapability(aliceAccount, Capability.Write.class).isEmpty());
		assertTrue(customerAlice.getCapability(aliceAccount, Capability.Read.class).isPresent());
		assertTrue(customerAlice.getCapability(aliceAccount, Capability.Write.class).isPresent());
		assertTrue(admin.getCapability(aliceAccount, Capability.Read.class).isPresent());
		assertTrue(admin.getCapability(aliceAccount, Capability.Write.class).isPresent());
	}

	@Test
	@DisplayName("Resource Write access should be denied without the right capability")
	void testResourceWriteAccessControl() {
		assertTrue(aliceAccount.getBalance(customerCharlie).isDenied());
		assertTrue(aliceAccount.setBalance(customerCharlie, 1000.0).isDenied());

		assertTrue(aliceAccount.setBalance(customerAlice, 1000.0).isAllowed());
		assertEquals(1000.0, aliceAccount.getBalance(customerAlice).getOrDefault(-1.0));
	}
}
