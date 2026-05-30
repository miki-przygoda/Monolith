package io.monolith.controllers;

import java.util.Optional;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import io.monolith.core.factories.UserFactory;
import io.monolith.services.AuthService;
import io.monolith.views.LoginPage;

public class LoginController {

	private final Stage stage;
	private final String cssUrl;
	private LoginPage loginPage;

	public LoginController(Stage stage, String cssUrl) {
		this.stage = stage;
		this.cssUrl = cssUrl;
	}

	public void show() {
		loginPage = new LoginPage();
		loginPage.setOnLogin(this::handleLogin);
		loginPage.setOnBack(() -> new LandingPageController(stage, cssUrl).show());
		setScene(loginPage.createView());
	}

	private void handleLogin(String name, String password) {
		if (name.isBlank() || password.isBlank()) {
			loginPage.showError("Please enter your username and password.");
			return;
		}

		Optional<UserFactory.AuthenticatedUser> result = AuthService.login(name, password);
		if (result.isPresent()) {
			showDashboard(result.get());
		} else {
			loginPage.showError("Invalid username or password.");
		}
	}

	private void showDashboard(UserFactory.AuthenticatedUser user) {
		new DashboardController(stage, cssUrl, user).show();
	}

	private void setScene(Parent root) {
		Scene scene = new Scene(root, 1000, 700);
		scene.getStylesheets().add(cssUrl);
		stage.setScene(scene);
	}
}
