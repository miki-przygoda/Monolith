package io.monolith.controllers;

import java.util.Optional;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import io.monolith.core.factories.UserFactory;
import io.monolith.services.AuthService;
import io.monolith.views.RegisterPage;

public class RegisterController {

	private final Stage stage;
	private final String cssUrl;
	private RegisterPage registerPage;

	public RegisterController(Stage stage, String cssUrl) {
		this.stage = stage;
		this.cssUrl = cssUrl;
	}

	public void show() {
		registerPage = new RegisterPage();
		registerPage.setOnRegister(this::handleRegister);
		registerPage.setOnBack(() -> new LandingPageController(stage, cssUrl).show());
		setScene(registerPage.createView());
	}

	private void handleRegister(String name, String password, String confirmPassword) {
		if (name.isBlank() || password.isBlank()) {
			registerPage.showError("All fields are required.");
			return;
		}
		if (name.length() < 2) {
			registerPage.showError("Name must be at least 2 characters.");
			return;
		}
		if (password.length() < 6) {
			registerPage.showError("Password must be at least 6 characters.");
			return;
		}
		if (!password.equals(confirmPassword)) {
			registerPage.showError("Passwords do not match.");
			return;
		}
		if (AuthService.usernameExists(name)) {
			registerPage.showError("That username is already taken.");
			return;
		}

		Optional<UserFactory.AuthenticatedUser> result = AuthService.register(name, password);
		if (result.isPresent()) {
			showDashboard(result.get());
		} else {
			registerPage.showError("Registration failed. The name may be reserved.");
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
