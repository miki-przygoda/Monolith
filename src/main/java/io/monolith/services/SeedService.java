package io.monolith.services;

import java.util.Optional;
import io.monolith.core.factories.AccountFactory;
import io.monolith.core.factories.ResourceFactory;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.AccessScope;
import io.monolith.core.models.Role;

public class SeedService {

	private static final String SEED_PASSWORD = "password";

	private SeedService() {
	}

	/**
	 * Seeds demo users and resources. Idempotent — skips any user that already
	 * exists, and only creates resources for users that were freshly created.
	 * Returns a status message suitable for display in the UI.
	 */
	public static String seed() {
		Optional<UserFactory.AuthenticatedUser> adminOpt = AuthService.seedUser("admin1", Role.ADMIN, SEED_PASSWORD);
		Optional<UserFactory.AuthenticatedUser> managerOpt = AuthService.seedUser("manager1", Role.MANAGER,
				SEED_PASSWORD);
		Optional<UserFactory.AuthenticatedUser> supportOpt = AuthService.seedUser("support1", Role.SUPPORT_STAFF,
				SEED_PASSWORD);
		Optional<UserFactory.AuthenticatedUser> customer1Opt = AuthService.seedUser("customer1", Role.CUSTOMER,
				SEED_PASSWORD);
		Optional<UserFactory.AuthenticatedUser> customer2Opt = AuthService.seedUser("customer2", Role.CUSTOMER,
				SEED_PASSWORD);

		boolean anyNew = adminOpt.isPresent() || managerOpt.isPresent() || supportOpt.isPresent()
				|| customer1Opt.isPresent() || customer2Opt.isPresent();

		if (!anyNew)
			return "Demo data is already seeded. Log in with any demo account.";

		// admin1 — PUBLIC resource visible to every role
		adminOpt.ifPresent(admin -> {
			ResourceFactory.createResource("Bank Announcement", AccessScope.PUBLIC, admin);
		});

		// manager1 — INTERNAL (Support+ can see) and CONFIDENTIAL (Manager+ only)
		managerOpt.ifPresent(manager -> {
			ResourceFactory.createResource("Q1 Internal Report", AccessScope.INTERNAL, manager);
			ResourceFactory.createResource("Risk Assessment", AccessScope.CONFIDENTIAL, manager);
		});

		// support1 — PUBLIC and INTERNAL to show support-level content
		supportOpt.ifPresent(support -> {
			ResourceFactory.createResource("Support FAQ", AccessScope.PUBLIC, support);
			ResourceFactory.createResource("Issue Tracker Notes", AccessScope.INTERNAL, support);
		});

		// customer1 — bank account + PRIVATE resource (only they and admin can see)
		customer1Opt.ifPresent(customer1 -> {
			AccountFactory.createBankAccount(customer1);
			ResourceFactory.createResource("My Budget Plan", AccessScope.PRIVATE, customer1);
		});

		// customer2 — bank account + PRIVATE resource owned by a different user
		customer2Opt.ifPresent(customer2 -> {
			AccountFactory.createBankAccount(customer2);
			ResourceFactory.createResource("Savings Goal", AccessScope.PRIVATE, customer2);
		});

		return "Demo data seeded! Log in with admin1, manager1, support1, customer1, or customer2 — password: \"password\"";
	}
}
