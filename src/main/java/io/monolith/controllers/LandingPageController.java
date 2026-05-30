package io.monolith.controllers;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import io.monolith.services.SeedService;
import io.monolith.views.LandingPage;

public class LandingPageController {

	private final Stage stage;
	private final String cssUrl;

	public LandingPageController(Stage stage, String cssUrl) {
		this.stage = stage;
		this.cssUrl = cssUrl;
	}

	public void show() {
		LandingPage page = new LandingPage();
		page.setOnLogin(this::handleLogin);
		page.setOnRegister(this::handleRegister);
		page.setOnSeed(SeedService::seed);
		setScene(page.createView());
	}

	private void handleLogin() {
		new LoginController(stage, cssUrl).show();
	}

	private void handleRegister() {
		new RegisterController(stage, cssUrl).show();
	}

	void setScene(Parent root) {
		Scene scene = new Scene(root, 1000, 700);
		scene.getStylesheets().add(cssUrl);
		stage.setScene(scene);
	}
}
