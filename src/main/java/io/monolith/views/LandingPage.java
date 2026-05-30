package io.monolith.views;

import java.util.function.Supplier;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public class LandingPage {

	private Runnable onLogin;
	private Runnable onRegister;
	private Supplier<String> onSeed;

	public void setOnLogin(Runnable handler) {
		this.onLogin = handler;
	}

	public void setOnRegister(Runnable handler) {
		this.onRegister = handler;
	}

	public void setOnSeed(Supplier<String> handler) {
		this.onSeed = handler;
	}

	public Parent createView() {

		VBox root = new VBox();
		root.getStyleClass().add("page-container");
		Label titleLabel = new Label("Welcome to Monolith");
		titleLabel.getStyleClass().add("title");

		Label subtitleLabel = new Label("Your Modern Banking Solution");
		subtitleLabel.getStyleClass().add("subtitle");

		Label descriptionLabel = new Label(
				"Manage your accounts, track transactions,\n" + "and achieve your financial goals.");
		descriptionLabel.getStyleClass().add("description");

		Button loginButton = new Button("Login");
		loginButton.getStyleClass().addAll("button", "button-primary");
		loginButton.setOnAction(e -> {
			if (onLogin != null)
				onLogin.run();
		});

		Button registerButton = new Button("Create Account");
		registerButton.getStyleClass().addAll("button", "button-secondary");
		registerButton.setOnAction(e -> {
			if (onRegister != null)
				onRegister.run();
		});

		Label seedStatus = new Label();
		seedStatus.getStyleClass().add("helper-text");
		seedStatus.setVisible(false);
		seedStatus.setManaged(false);

		Button seedButton = new Button("Seed Demo Data");
		seedButton.getStyleClass().addAll("button", "button-outline");
		seedButton.setOnAction(e -> {
			if (onSeed != null) {
				String msg = onSeed.get();
				seedStatus.setText(msg);
				seedStatus.setVisible(true);
				seedStatus.setManaged(true);
			}
		});

		root.getChildren().addAll(titleLabel, subtitleLabel, descriptionLabel, loginButton, registerButton, seedButton,
				seedStatus);

		return root;
	}
}
