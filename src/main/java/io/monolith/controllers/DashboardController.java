package io.monolith.controllers;

import java.util.List;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import io.monolith.core.AccessPolicy;
import io.monolith.core.ResourceRegistry;
import io.monolith.core.factories.AccountFactory;
import io.monolith.core.factories.ResourceFactory;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.AccessScope;
import io.monolith.core.models.Account;
import io.monolith.core.models.Resource;
import io.monolith.services.ServiceManager;
import io.monolith.views.DashboardPage;

public class DashboardController {

	private final Stage stage;
	private final String cssUrl;
	private final UserFactory.AuthenticatedUser user;

	public DashboardController(Stage stage, String cssUrl, UserFactory.AuthenticatedUser user) {
		this.stage = stage;
		this.cssUrl = cssUrl;
		this.user = user;
	}

	public void show() {
		List<Account> accounts = ResourceRegistry.getOwnedAccounts(user.data().id());
		List<Resource> resources = ResourceRegistry.getVisibleResources(user);

		DashboardPage page = new DashboardPage(user, accounts, resources);
		page.setOnLogout(() -> new LandingPageController(stage, cssUrl).show());
		page.setOnCreateAccount(this::handleCreateAccount);
		page.setOnCreateResource(this::handleCreateResource);
		page.setOnAddBalance(this::handleAddBalance);
		page.setOnViewResource(this::handleViewResource);
		setScene(page.createView());
	}

	private void handleCreateAccount() {
		AccountFactory.createBankAccount(user);
		show();
	}

	private String handleCreateResource(String name, AccessScope scope) {
		if (name == null || name.isBlank())
			return "Resource name cannot be empty.";
		if (!AccessPolicy.allowedCreationScopes(user.data().role()).contains(scope))
			return "Scope not permitted for your role.";
		String resourceId = user.data().id() + "_" + name.trim();
		if (ResourceRegistry.exists(resourceId))
			return "A resource named \"" + name.trim() + "\" already exists.";
		ResourceFactory.createResource(name.trim(), scope, user);
		show();
		return null;
	}

	private void handleAddBalance(Account account, double amount) {
		if (account.addBalance(user, amount).isAllowed()) {
			ServiceManager.getInstance().persistResource(user, account);
		}
		show();
	}

	private void handleViewResource(Resource resource) {
		new ResourceDetailController(stage, cssUrl, user, resource, this::show).show();
	}

	private void setScene(Parent root) {
		Scene scene = new Scene(root, 1000, 700);
		scene.getStylesheets().add(cssUrl);
		stage.setScene(scene);
	}
}
