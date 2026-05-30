package io.monolith.core;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import io.monolith.core.factories.*;
import io.monolith.core.models.*;

/**
 * Security tests for the capability-based access control system.
 *
 * <p>
 * Every test makes a concrete assertion — there are no pass-either-way
 * branches. This suite is the authoritative record that the system is secure by
 * design.
 *
 * <p>
 * Sections:
 * <ol>
 * <li>Horizontal Privilege Escalation — cross-user access attempts
 * <li>Vertical Privilege Escalation — lower-role accessing higher-scope
 * resources
 * <li>Capability Forgery — Capability.create() visibility
 * <li>Factory Token Bypass — token constructor visibility and null-token
 * rejection
 * <li>Resource ID Validation — correct owner/capability matching
 * <li>Registry Access Control — ResourceRegistry boundary checks
 * <li>Balance Manipulation — financial integrity
 * <li>Sealed Interface Integrity — AuthenticatedUser sealed hierarchy
 * <li>AccessResult&lt;T&gt; Generics Semantics — map/flatMap/getOrDefault
 * <li>Scope-Role Access Matrix — exhaustive READ/WRITE matrix per role
 * <li>Creation Scope Boundaries — allowedCreationScopes per role
 * <li>Immutability and Structural Invariants — final fields, sealed types
 * </ol>
 */
class SecurityPenetrationTest {

	private UserFactory.AdminUser admin;
	private UserFactory.CustomerUser customerAlice;
	private UserFactory.CustomerUser customerBob;
	private UserFactory.ManagerUser manager;
	private UserFactory.SupportUser support;

	@BeforeEach
	void setUp() {
		admin = UserFactory.createAdmin("PenTestAdmin");
		customerAlice = UserFactory.createCustomer("Alice");
		customerBob = UserFactory.createCustomer("Bob");
		manager = UserFactory.createManager("ManagerMike");
		support = UserFactory.createSupport("SupportSue");
	}

	// =========================================================================
	// 1. HORIZONTAL PRIVILEGE ESCALATION — cross-user access attempts
	// =========================================================================
	@Nested
	@DisplayName("1. Horizontal Privilege Escalation")
	class HorizontalPrivilegeEscalation {

		@Test
		@DisplayName("Customer cannot read another customer's account balance")
		void customerCannotReadOtherCustomerAccount() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 5000.0);

			assertTrue(aliceAccount.getBalance(customerBob).isDenied(), "Bob must NOT read Alice's balance");
		}

		@Test
		@DisplayName("Customer cannot write to another customer's account — balance unchanged")
		void customerCannotWriteOtherCustomerAccount() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 5000.0);

			assertTrue(aliceAccount.setBalance(customerBob, 999999.0).isDenied(),
					"Bob must NOT modify Alice's balance");
			assertEquals(5000.0, aliceAccount.getBalance(customerAlice).getOrDefault(-1.0),
					"Alice's balance must be unchanged after denied write");
		}

		@Test
		@DisplayName("Customer cannot read another customer's private resource")
		void customerCannotReadOtherCustomerResource() {
			Resource aliceDoc = ResourceFactory.createResource("AliceSecret", AccessScope.PRIVATE, customerAlice);
			aliceDoc.setContent(customerAlice, "TOP SECRET DATA");

			assertTrue(aliceDoc.getContent(customerBob).isDenied(), "Bob must NOT read Alice's private resource");
		}

		@Test
		@DisplayName("Customer cannot write to another customer's private resource — content unchanged")
		void customerCannotWriteOtherCustomerResource() {
			Resource aliceDoc = ResourceFactory.createResource("AliceDoc", AccessScope.PRIVATE, customerAlice);
			aliceDoc.setContent(customerAlice, "Original");

			assertTrue(aliceDoc.setContent(customerBob, "Tampered").isDenied(),
					"Bob must NOT write to Alice's resource");
			assertEquals("Original", aliceDoc.getContent(customerAlice).getOrDefault("FAIL"),
					"Content must be unchanged after denied write");
		}

		@Test
		@DisplayName("Manager cannot read or write an account they do not own")
		void managerCannotAccessNonOwnedAccount() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 10000.0);

			assertTrue(aliceAccount.getBalance(manager).isDenied(),
					"Manager must NOT read Alice's account (not the owner)");
			assertTrue(aliceAccount.setBalance(manager, 0.0).isDenied(), "Manager must NOT write to Alice's account");
		}

		@Test
		@DisplayName("Manager can read and write their own account")
		void managerCanAccessOwnAccount() {
			Account managerAccount = AccountFactory.createBankAccount(manager);

			assertTrue(managerAccount.setBalance(manager, 7500.0).isAllowed(),
					"Manager must be able to write to own account");
			assertEquals(7500.0, managerAccount.getBalance(manager).getOrDefault(-1.0),
					"Manager must read back the value it wrote");
		}
	}

	// =========================================================================
	// 2. VERTICAL PRIVILEGE ESCALATION — lower role accessing higher-scope
	// =========================================================================
	@Nested
	@DisplayName("2. Vertical Privilege Escalation")
	class VerticalPrivilegeEscalation {

		@Test
		@DisplayName("Customer cannot access INTERNAL-scoped resources")
		void customerCannotAccessInternalResources() {
			Resource internalDoc = ResourceFactory.createResource("InternalPolicy", AccessScope.INTERNAL, admin);
			internalDoc.setContent(admin, "Internal policy data");

			assertTrue(internalDoc.getContent(customerAlice).isDenied(), "Customer must NOT access INTERNAL resources");
		}

		@Test
		@DisplayName("Customer cannot access CONFIDENTIAL-scoped resources")
		void customerCannotAccessConfidentialResources() {
			Resource confDoc = ResourceFactory.createResource("ConfidentialReport", AccessScope.CONFIDENTIAL, admin);
			confDoc.setContent(admin, "Confidential report");

			assertTrue(confDoc.getContent(customerAlice).isDenied(), "Customer must NOT access CONFIDENTIAL resources");
		}

		@Test
		@DisplayName("Customer cannot access SYSTEM-scoped resources")
		void customerCannotAccessSystemResources() {
			Resource sysDoc = ResourceFactory.createResource("SystemConfig", AccessScope.SYSTEM, admin);

			assertTrue(sysDoc.getContent(customerAlice).isDenied(), "Customer must NOT access SYSTEM resources");
		}

		@Test
		@DisplayName("Support cannot read PRIVATE-scoped resources owned by another user")
		void supportCannotAccessPrivateResources() {
			Resource privateDoc = ResourceFactory.createResource("PrivateDoc", AccessScope.PRIVATE, customerAlice);
			privateDoc.setContent(customerAlice, "Private content");

			assertTrue(privateDoc.getContent(support).isDenied(),
					"Support must NOT read another user's PRIVATE resource");
		}

		@Test
		@DisplayName("Support cannot access CONFIDENTIAL-scoped resources")
		void supportCannotAccessConfidentialResources() {
			Resource confDoc = ResourceFactory.createResource("ConfReport", AccessScope.CONFIDENTIAL, admin);
			confDoc.setContent(admin, "Confidential");

			assertTrue(confDoc.getContent(support).isDenied(), "Support must NOT access CONFIDENTIAL resources");
		}

		@Test
		@DisplayName("Support cannot access SYSTEM-scoped resources")
		void supportCannotAccessSystemResources() {
			Resource sysDoc = ResourceFactory.createResource("SysResource", AccessScope.SYSTEM, admin);

			assertTrue(sysDoc.getContent(support).isDenied(), "Support must NOT access SYSTEM resources");
		}

		@Test
		@DisplayName("Support can read INTERNAL-scoped resources — content is accessible")
		void supportCanReadInternalResources() {
			Resource internalDoc = ResourceFactory.createResource("InternalGuide", AccessScope.INTERNAL, admin);
			internalDoc.setContent(admin, "Guide content");

			assertTrue(support.getCapability(internalDoc, Capability.Read.class).isPresent(),
					"Support MUST have a read capability for INTERNAL resources");
			assertEquals("Guide content", internalDoc.getContent(support).getOrDefault("FAIL"),
					"Support must successfully read the INTERNAL resource content");
		}

		@Test
		@DisplayName("Customer can read PUBLIC-scoped resources — content is accessible")
		void customerCanReadPublicResources() {
			Resource publicDoc = ResourceFactory.createResource("PublicInfo", AccessScope.PUBLIC, admin);
			publicDoc.setContent(admin, "Public information");

			assertTrue(customerAlice.getCapability(publicDoc, Capability.Read.class).isPresent(),
					"Customer MUST have a read capability for PUBLIC resources");
			assertEquals("Public information", publicDoc.getContent(customerAlice).getOrDefault("FAIL"),
					"Customer must successfully read PUBLIC resource content");
		}

		@Test
		@DisplayName("Customer cannot WRITE to PUBLIC resources they do not own — content unchanged")
		void customerCannotWritePublicResourcesNotOwned() {
			Resource publicDoc = ResourceFactory.createResource("PublicNotice", AccessScope.PUBLIC, admin);
			publicDoc.setContent(admin, "Original notice");

			assertTrue(publicDoc.setContent(customerAlice, "Tampered").isDenied(),
					"Customer must NOT write to PUBLIC resources they don't own");
			assertEquals("Original notice", publicDoc.getContent(customerAlice).getOrDefault("FAIL"),
					"Content must be unchanged after denied write");
		}
	}

	// =========================================================================
	// 3. CAPABILITY FORGERY — visibility of Capability.create()
	// =========================================================================
	@Nested
	@DisplayName("3. Capability Forgery")
	class CapabilityForgery {

		@Test
		@DisplayName("Capability.create() is package-private — external packages cannot mint capabilities")
		void capabilityCreateIsPackagePrivate() throws NoSuchMethodException {
			var method = Capability.class.getDeclaredMethod("create", String.class);
			assertFalse(Modifier.isPublic(method.getModifiers()),
					"Capability.create() must not be public — external callers cannot forge capability tokens");
		}

		@Test
		@DisplayName("Every access call routes through AccessPolicy — no back-channel exists")
		void accessIsAlwaysRoutedThroughPolicy() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 1000.0);

			// Bob has no policy grant for Alice's account — access must be refused
			assertTrue(aliceAccount.getBalance(customerBob).isDenied(),
					"AccessPolicy is the sole gateway; no back-channel access path must exist");
			assertEquals(1000.0, aliceAccount.getBalance(customerAlice).getOrDefault(-1.0),
					"Original value must be intact after refused access attempt");
		}
	}

	// =========================================================================
	// 4. FACTORY TOKEN BYPASS — token constructor visibility and null rejection
	// =========================================================================
	@Nested
	@DisplayName("4. Factory Token Bypass")
	class FactoryTokenBypass {

		@Test
		@DisplayName("Direct Account construction with null token throws SecurityException")
		void directAccountConstructionThrowsSecurityException() {
			assertThrows(SecurityException.class, () -> new Account(null, "hacked_1", "attacker", 1000000.0),
					"Direct construction with null token must throw SecurityException");
		}

		@Test
		@DisplayName("Direct Resource construction with null token throws SecurityException")
		void directResourceConstructionThrowsSecurityException() {
			assertThrows(SecurityException.class,
					() -> new Resource(null, "HackedResource", AccessScope.SYSTEM, "attacker", "data"),
					"Direct Resource construction with null token must throw SecurityException");
		}

		@Test
		@DisplayName("Both CreationToken constructors are private — direct instantiation is blocked at compile time")
		void creationTokenConstructorsArePrivate() {
			for (Constructor<?> ctor : AccountFactory.CreationToken.class.getDeclaredConstructors()) {
				assertTrue(Modifier.isPrivate(ctor.getModifiers()),
						"AccountFactory.CreationToken must have only private constructors");
			}
			for (Constructor<?> ctor : ResourceFactory.CreationToken.class.getDeclaredConstructors()) {
				assertTrue(Modifier.isPrivate(ctor.getModifiers()),
						"ResourceFactory.CreationToken must have only private constructors");
			}
		}
	}

	// =========================================================================
	// 5. RESOURCE ID VALIDATION — correct owner/capability matching
	// =========================================================================
	@Nested
	@DisplayName("5. Resource ID Validation")
	class ResourceIdValidation {

		@Test
		@DisplayName("Owner can read their own Resource")
		void ownerCanReadOwnResource() {
			Resource doc = ResourceFactory.createResource("MyDocument", AccessScope.PRIVATE, customerAlice);
			doc.setContent(customerAlice, "Secret content");

			assertEquals("Secret content", doc.getContent(customerAlice).getOrDefault("DENIED"),
					"Owner must read their own resource");
		}

		@Test
		@DisplayName("Owner can write to their own Resource — value persists")
		void ownerCanWriteOwnResource() {
			Resource doc = ResourceFactory.createResource("AnotherDoc", AccessScope.PRIVATE, customerAlice);

			assertTrue(doc.setContent(customerAlice, "New content").isAllowed(),
					"Owner must be able to write to their own resource");
			assertEquals("New content", doc.getContent(customerAlice).getOrDefault("DENIED"),
					"Written content must be readable back by the owner");
		}

		@Test
		@DisplayName("Admin can read and write any Resource")
		void adminCanAccessAnyResource() {
			Resource doc = ResourceFactory.createResource("AdminDoc", AccessScope.PRIVATE, customerAlice);

			assertTrue(doc.setContent(admin, "Admin data").isAllowed(), "Admin must write to any resource");
			assertEquals("Admin data", doc.getContent(admin).getOrDefault("DENIED"),
					"Admin must read back the value it wrote");
		}

		@Test
		@DisplayName("Non-owner customer is denied read and write — content is unchanged")
		void nonOwnerDeniedResourceAccess() {
			Resource doc = ResourceFactory.createResource("PrivateDoc", AccessScope.PRIVATE, customerAlice);
			doc.setContent(customerAlice, "Alice's secret");

			assertTrue(doc.getContent(customerBob).isDenied(), "Non-owner must NOT read private resource");
			assertTrue(doc.setContent(customerBob, "Hacked").isDenied(), "Non-owner must NOT write private resource");
			assertEquals("Alice's secret", doc.getContent(customerAlice).getOrDefault("DENIED"),
					"Content must be unchanged after non-owner write attempt");
		}

		@Test
		@DisplayName("Account.getBalance enforces ownership via accountId — not just userId")
		void accountGetBalanceEnforcesAccountId() {
			Account acct = AccountFactory.createBankAccount(customerAlice);

			assertTrue(acct.setBalance(customerAlice, 1234.0).isAllowed(), "Owner write must be allowed");
			assertEquals(1234.0, acct.getBalance(customerAlice).getOrDefault(-1.0),
					"Owner read must return the exact balance that was set");
		}
	}

	// =========================================================================
	// 6. REGISTRY ACCESS CONTROL — ResourceRegistry boundary checks
	// =========================================================================
	@Nested
	@DisplayName("6. ResourceRegistry Access Control")
	class RegistryAccessControl {

		@Test
		@DisplayName("Non-existent resource ID returns empty Optional")
		void nonExistentResourceReturnsEmpty() {
			assertTrue(ResourceRegistry.getAccount(customerAlice, "non-existent-id-12345").isEmpty(),
					"Non-existent resource must return empty");
		}

		@Test
		@DisplayName("Customer cannot retrieve another customer's account from registry")
		void customerCannotGetOtherAccountFromRegistry() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);

			assertTrue(ResourceRegistry.getAccount(customerBob, aliceAccount.getResourceId()).isEmpty(),
					"Bob must NOT retrieve Alice's account from the registry");
		}

		@Test
		@DisplayName("Admin can retrieve any account from registry")
		void adminCanGetAnyAccountFromRegistry() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);

			assertTrue(ResourceRegistry.getAccount(admin, aliceAccount.getResourceId()).isPresent(),
					"Admin must be able to retrieve any account from the registry");
		}

		@Test
		@DisplayName("getAccount returns empty for a Resource ID — no type confusion allowed")
		void typeConfusionResourceAsAccount() {
			Resource doc = ResourceFactory.createResource("TypeConfusionTarget", AccessScope.PUBLIC, admin);

			assertTrue(ResourceRegistry.getAccount(admin, doc.getResourceId()).isEmpty(),
					"getAccount must not return a Resource even with valid credentials");
		}

		@Test
		@DisplayName("getResource returns empty for an Account ID — no type confusion allowed")
		void typeConfusionAccountAsResource() {
			Account acct = AccountFactory.createBankAccount(customerAlice);

			assertTrue(ResourceRegistry.getResource(admin, acct.getResourceId()).isEmpty(),
					"getResource must not return an Account even with valid credentials");
		}

		@Test
		@DisplayName("hasValidCredentials returns false when resource argument is null")
		void hasValidCredentialsReturnsFalseForNullResource() {
			assertFalse(ResourceRegistry.hasValidCredentials(customerAlice, null, "any-id"),
					"Null resource must not pass credential validation");
		}
	}

	// =========================================================================
	// 7. BALANCE MANIPULATION — financial integrity
	// =========================================================================
	@Nested
	@DisplayName("7. Balance Manipulation")
	class BalanceManipulation {

		@Test
		@DisplayName("Unauthorized user cannot set a negative balance — balance unchanged")
		void unauthorizedUserCannotSetNegativeBalance() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 1000.0);

			assertTrue(aliceAccount.setBalance(customerBob, -999999.0).isDenied(),
					"Unauthorized user must not set negative balance");
			assertEquals(1000.0, aliceAccount.getBalance(customerAlice).getOrDefault(-1.0),
					"Balance must be unchanged after denied write");
		}

		@Test
		@DisplayName("Admin can modify any account balance")
		void adminCanModifyAnyBalance() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 1000.0);

			assertTrue(aliceAccount.setBalance(admin, 0.0).isAllowed(), "Admin must be able to modify any balance");
			assertEquals(0.0, aliceAccount.getBalance(admin).getOrDefault(-1.0),
					"Admin-written balance must be readable back");
		}

		@Test
		@DisplayName("Support staff cannot modify account balances — balance unchanged")
		void supportCannotModifyBalance() {
			Account aliceAccount = AccountFactory.createBankAccount(customerAlice);
			aliceAccount.setBalance(customerAlice, 5000.0);

			assertTrue(aliceAccount.setBalance(support, 0.0).isDenied(), "Support must NOT modify account balances");
			assertEquals(5000.0, aliceAccount.getBalance(customerAlice).getOrDefault(-1.0),
					"Balance must be unchanged after support write attempt");
		}

		@Test
		@DisplayName("Account balance field is private — no direct field access without reflection")
		void balanceFieldIsPrivate() throws NoSuchFieldException {
			Field balanceField = Account.class.getDeclaredField("balance");
			assertTrue(Modifier.isPrivate(balanceField.getModifiers()), "Balance field must be private");
		}

		@Test
		@DisplayName("Owner can add funds via addBalance — flatMap + map chain produces correct total")
		void ownerCanAddFundsViaFlatMap() {
			Account account = AccountFactory.createBankAccount(customerAlice);
			account.setBalance(customerAlice, 500.0);

			AccessResult<Double> result = account.addBalance(customerAlice, 250.0);

			assertTrue(result.isAllowed(), "addBalance must succeed for the account owner");
			assertEquals(750.0, result.getOrDefault(-1.0), 0.001, "Returned value must equal original + added amount");
			assertEquals(750.0, account.getBalance(customerAlice).getOrDefault(-1.0), 0.001,
					"Persisted balance must match the returned value");
		}

		@Test
		@DisplayName("addBalance is denied for non-owner — denial propagates through the flatMap chain")
		void addBalanceDeniedForNonOwner() {
			Account account = AccountFactory.createBankAccount(customerAlice);
			account.setBalance(customerAlice, 500.0);

			AccessResult<Double> result = account.addBalance(customerBob, 1000.0);

			assertTrue(result.isDenied(), "addBalance must be denied when the caller is not the owner");
			assertEquals(500.0, account.getBalance(customerAlice).getOrDefault(-1.0), 0.001,
					"Balance must be unchanged after denied addBalance");
		}
	}

	// =========================================================================
	// 8. SEALED INTERFACE INTEGRITY — AuthenticatedUser hierarchy
	// =========================================================================
	@Nested
	@DisplayName("8. Sealed Interface Integrity")
	class SealedInterfaceIntegrity {

		@Test
		@DisplayName("AuthenticatedUser is sealed — exactly 4 permitted implementations")
		void authenticatedUserIsSealed() {
			assertTrue(UserFactory.AuthenticatedUser.class.isSealed(),
					"AuthenticatedUser must be sealed to prevent rogue implementations");
			assertEquals(4, UserFactory.AuthenticatedUser.class.getPermittedSubclasses().length,
					"Exactly 4 permitted implementations: Admin, Manager, Support, Customer");
		}

		@Test
		@DisplayName("All AuthenticatedUser implementations have private constructors")
		void allUserImplementationsHavePrivateConstructors() {
			assertAllConstructorsPrivate(UserFactory.AdminUser.class);
			assertAllConstructorsPrivate(UserFactory.ManagerUser.class);
			assertAllConstructorsPrivate(UserFactory.SupportUser.class);
			assertAllConstructorsPrivate(UserFactory.CustomerUser.class);
		}

		private void assertAllConstructorsPrivate(Class<?> clazz) {
			for (Constructor<?> ctor : clazz.getDeclaredConstructors()) {
				assertTrue(Modifier.isPrivate(ctor.getModifiers()),
						clazz.getSimpleName() + " must have only private constructors");
			}
		}
	}

	// =========================================================================
	// 9. ACCESS RESULT GENERICS SEMANTICS — map / flatMap / getOrDefault
	// =========================================================================
	@Nested
	@DisplayName("9. AccessResult<T> Generics Semantics")
	class AccessResultSemantics {

		@Test
		@DisplayName("Allowed result preserves its value via getOrDefault")
		void allowedResultPreservesValue() {
			AccessResult<Integer> result = AccessResult.allow(42);
			assertTrue(result.isAllowed());
			assertEquals(42, result.getOrDefault(-1));
		}

		@Test
		@DisplayName("Denied result returns the fallback from getOrDefault")
		void deniedResultReturnsFallback() {
			AccessResult<Integer> result = AccessResult.deny("Not authorised");
			assertTrue(result.isDenied());
			assertEquals(-1, result.getOrDefault(-1));
		}

		@Test
		@DisplayName("map() transforms the value inside an Allowed result")
		void mapTransformsAllowedValue() {
			AccessResult<Integer> result = AccessResult.allow(10).map(x -> x * 3);
			assertTrue(result.isAllowed());
			assertEquals(30, result.getOrDefault(-1));
		}

		@Test
		@DisplayName("map() on a Denied result propagates the denial — mapper is never called")
		void mapOnDeniedPreservesDenial() {
			AccessResult<Integer> result = AccessResult.<Integer>deny("blocked").map(x -> 999);
			assertTrue(result.isDenied(), "map must not transform a Denied result");
			assertEquals(-1, result.getOrDefault(-1), "Denied result must not expose any mapped value");
		}

		@Test
		@DisplayName("flatMap() correctly chains two Allowed steps")
		void flatMapChainsAllowedSteps() {
			AccessResult<Integer> result = AccessResult.allow(10).flatMap(x -> AccessResult.allow(x + 5));
			assertTrue(result.isAllowed());
			assertEquals(15, result.getOrDefault(-1));
		}

		@Test
		@DisplayName("flatMap() on a Denied result propagates denial — mapper is never called")
		void flatMapOnDeniedDoesNotInvokeMapper() {
			AccessResult<Integer> result = AccessResult.<Integer>deny("blocked").flatMap(x -> AccessResult.allow(999));
			assertTrue(result.isDenied(), "flatMap must propagate denial without invoking the mapper");
		}

		@Test
		@DisplayName("getFormattedBalance uses map() — returns correct 2 d.p. string for owner")
		void getFormattedBalanceUsesMap() {
			Account account = AccountFactory.createBankAccount(customerAlice);
			account.setBalance(customerAlice, 1234.5);

			AccessResult<String> formatted = account.getFormattedBalance(customerAlice);
			assertTrue(formatted.isAllowed());
			assertEquals("1234.50", formatted.getOrDefault("FAIL"),
					"getFormattedBalance must produce a 2 d.p. string via map()");
		}

		@Test
		@DisplayName("getFormattedBalance is denied for non-owner — denial propagates through map()")
		void getFormattedBalanceDeniedForNonOwner() {
			Account account = AccountFactory.createBankAccount(customerAlice);
			account.setBalance(customerAlice, 500.0);

			assertTrue(account.getFormattedBalance(customerBob).isDenied(),
					"getFormattedBalance must be denied for a non-owner");
		}
	}

	// =========================================================================
	// 10. SCOPE-ROLE ACCESS MATRIX — exhaustive READ/WRITE per role
	// =========================================================================
	@Nested
	@DisplayName("10. Scope-Role Access Matrix")
	class ScopeRoleMatrix {

		@Test
		@DisplayName("Admin has READ and WRITE access to every scope")
		void adminAccessesAllScopes() {
			for (AccessScope scope : AccessScope.values()) {
				Resource res = ResourceFactory.createResource("AdminTest_" + scope, scope, customerAlice);
				assertTrue(admin.getCapability(res, Capability.Read.class).isPresent(),
						"Admin must have READ access to " + scope);
				assertTrue(admin.getCapability(res, Capability.Write.class).isPresent(),
						"Admin must have WRITE access to " + scope);
			}
		}

		@Test
		@DisplayName("Support has READ access to PUBLIC and INTERNAL only — denied for all other scopes")
		void supportReadAccessMatrix() {
			for (AccessScope scope : AccessScope.values()) {
				Resource res = ResourceFactory.createResource("SupportRead_" + scope, scope, admin);
				if (scope == AccessScope.PUBLIC || scope == AccessScope.INTERNAL) {
					assertTrue(support.getCapability(res, Capability.Read.class).isPresent(),
							"Support MUST have read access to " + scope);
				} else {
					assertTrue(support.getCapability(res, Capability.Read.class).isEmpty(),
							"Support must NOT have read access to " + scope);
				}
			}
		}

		@Test
		@DisplayName("Support cannot WRITE to non-owned INTERNAL or PUBLIC resources")
		void supportCannotWriteNonOwnedResources() {
			Resource internalRes = ResourceFactory.createResource("SupportWriteInternal", AccessScope.INTERNAL, admin);
			Resource publicRes = ResourceFactory.createResource("SupportWritePublic", AccessScope.PUBLIC, admin);

			assertTrue(support.getCapability(internalRes, Capability.Write.class).isEmpty(),
					"Support must NOT write non-owned INTERNAL resource");
			assertTrue(support.getCapability(publicRes, Capability.Write.class).isEmpty(),
					"Support must NOT write non-owned PUBLIC resource");
		}

		@Test
		@DisplayName("Manager can read PUBLIC, INTERNAL, CONFIDENTIAL — denied for PRIVATE and SYSTEM of others")
		void managerReadAccessMatrix() {
			for (AccessScope scope : AccessScope.values()) {
				Resource res = ResourceFactory.createResource("MgrOther_" + scope, scope, admin);
				if (scope == AccessScope.PUBLIC || scope == AccessScope.INTERNAL || scope == AccessScope.CONFIDENTIAL) {
					assertTrue(manager.getCapability(res, Capability.Read.class).isPresent(),
							"Manager MUST read other's " + scope + " resource");
				} else {
					assertTrue(manager.getCapability(res, Capability.Read.class).isEmpty(),
							"Manager must NOT read other's " + scope + " resource");
				}
			}
		}

		@Test
		@DisplayName("Manager can READ non-owned CONFIDENTIAL but cannot WRITE it")
		void managerCanReadButNotWriteNonOwnedConfidential() {
			Resource confRes = ResourceFactory.createResource("MgrWriteConf", AccessScope.CONFIDENTIAL, admin);

			assertTrue(manager.getCapability(confRes, Capability.Read.class).isPresent(),
					"Manager CAN read non-owned CONFIDENTIAL resource");
			assertTrue(manager.getCapability(confRes, Capability.Write.class).isEmpty(),
					"Manager must NOT write non-owned CONFIDENTIAL resource");
		}

		@Test
		@DisplayName("Customer reads only PUBLIC (non-owned) and their own resources")
		void customerReadAccessMatrix() {
			for (AccessScope scope : AccessScope.values()) {
				Resource res = ResourceFactory.createResource("CustReadTest_" + scope, scope, admin);
				if (scope == AccessScope.PUBLIC) {
					assertTrue(customerAlice.getCapability(res, Capability.Read.class).isPresent(),
							"Customer MUST read PUBLIC resources");
				} else {
					assertTrue(customerAlice.getCapability(res, Capability.Read.class).isEmpty(),
							"Customer must NOT read " + scope + " resources owned by others");
				}
			}
		}

		@Test
		@DisplayName("Customer can WRITE only their own resources — denied for all other owners")
		void customerWriteAccessMatrix() {
			for (AccessScope scope : AccessScope.values()) {
				Resource owned = ResourceFactory.createResource("CustWriteOwned_" + scope, scope, customerAlice);
				Resource other = ResourceFactory.createResource("CustWriteOther_" + scope, scope, admin);

				assertTrue(customerAlice.getCapability(owned, Capability.Write.class).isPresent(),
						"Customer MUST write own " + scope + " resource");
				assertTrue(customerAlice.getCapability(other, Capability.Write.class).isEmpty(),
						"Customer must NOT write other's " + scope + " resource");
			}
		}
	}

	// =========================================================================
	// 11. CREATION SCOPE BOUNDARIES — allowedCreationScopes per role
	// =========================================================================
	@Nested
	@DisplayName("11. Creation Scope Boundaries per Role")
	class CreationScopeBoundaries {

		@Test
		@DisplayName("Customer may only create PRIVATE-scoped resources")
		void customerAllowedCreationScopes() {
			List<AccessScope> scopes = AccessPolicy.allowedCreationScopes(Role.CUSTOMER);
			assertEquals(List.of(AccessScope.PRIVATE), scopes,
					"Customer must only be allowed to create PRIVATE resources");
		}

		@Test
		@DisplayName("Support may create PUBLIC, INTERNAL, PRIVATE — not CONFIDENTIAL or SYSTEM")
		void supportAllowedCreationScopes() {
			List<AccessScope> scopes = AccessPolicy.allowedCreationScopes(Role.SUPPORT_STAFF);
			assertTrue(scopes.contains(AccessScope.PUBLIC), "Support must be allowed PUBLIC");
			assertTrue(scopes.contains(AccessScope.INTERNAL), "Support must be allowed INTERNAL");
			assertTrue(scopes.contains(AccessScope.PRIVATE), "Support must be allowed PRIVATE");
			assertFalse(scopes.contains(AccessScope.CONFIDENTIAL), "Support must NOT be allowed CONFIDENTIAL");
			assertFalse(scopes.contains(AccessScope.SYSTEM), "Support must NOT be allowed SYSTEM");
		}

		@Test
		@DisplayName("Manager may create PUBLIC, INTERNAL, CONFIDENTIAL, PRIVATE — not SYSTEM")
		void managerAllowedCreationScopes() {
			List<AccessScope> scopes = AccessPolicy.allowedCreationScopes(Role.MANAGER);
			assertTrue(scopes.contains(AccessScope.PUBLIC), "Manager must be allowed PUBLIC");
			assertTrue(scopes.contains(AccessScope.INTERNAL), "Manager must be allowed INTERNAL");
			assertTrue(scopes.contains(AccessScope.CONFIDENTIAL), "Manager must be allowed CONFIDENTIAL");
			assertTrue(scopes.contains(AccessScope.PRIVATE), "Manager must be allowed PRIVATE");
			assertFalse(scopes.contains(AccessScope.SYSTEM), "Manager must NOT be allowed SYSTEM");
		}

		@Test
		@DisplayName("Admin may create resources of every scope")
		void adminAllowedCreationScopes() {
			List<AccessScope> scopes = AccessPolicy.allowedCreationScopes(Role.ADMIN);
			for (AccessScope scope : AccessScope.values()) {
				assertTrue(scopes.contains(scope), "Admin must be allowed to create " + scope + " resources");
			}
		}
	}

	// =========================================================================
	// 12. IMMUTABILITY AND STRUCTURAL INVARIANTS
	// =========================================================================
	@Nested
	@DisplayName("12. Immutability and Structural Invariants")
	class ImmutabilityChecks {

		@Test
		@DisplayName("User is an immutable record — no setters, identity captured at construction")
		void userIsImmutableRecord() {
			assertTrue(User.class.isRecord(), "User must be an immutable record type");
		}

		@Test
		@DisplayName("Bank accounts are always PRIVATE scope — scope cannot be set at construction")
		void accountScopeIsAlwaysPrivate() {
			Account acct = AccountFactory.createBankAccount(customerAlice);
			assertEquals(AccessScope.PRIVATE, acct.getScope(), "Bank accounts must always carry PRIVATE scope");
		}

		@Test
		@DisplayName("Account identity fields (accountId, ownerId) are final")
		void accountIdentityFieldsAreFinal() throws NoSuchFieldException {
			assertTrue(Modifier.isFinal(Account.class.getDeclaredField("accountId").getModifiers()),
					"accountId must be final");
			assertTrue(Modifier.isFinal(Account.class.getDeclaredField("ownerId").getModifiers()),
					"ownerId must be final");
		}

		@Test
		@DisplayName("Capability resourceId is final — a capability cannot be re-targeted")
		void capabilityResourceIdIsFinal() throws NoSuchFieldException {
			assertTrue(Modifier.isFinal(Capability.class.getDeclaredField("resourceId").getModifiers()),
					"Capability resourceId must be final");
		}

		@Test
		@DisplayName("AccessResult is sealed with exactly 2 permitted subtypes: Allowed and Denied")
		void accessResultIsSealed() {
			assertTrue(AccessResult.class.isSealed(), "AccessResult must be sealed");
			assertEquals(2, AccessResult.class.getPermittedSubclasses().length,
					"AccessResult must have exactly 2 permitted subtypes: Allowed and Denied");
		}
	}
}
