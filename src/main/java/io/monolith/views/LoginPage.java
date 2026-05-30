package io.monolith.views;

import java.util.function.BiConsumer;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public class LoginPage {

	private BiConsumer<String, String> onLogin;
	private Runnable onBack;
	private Label errorLabel;

	public void setOnLogin(BiConsumer<String, String> handler) {
		this.onLogin = handler;
	}

	public void setOnBack(Runnable handler) {
		this.onBack = handler;
	}

	public void showError(String message) {
		errorLabel.setText(message);
		errorLabel.setVisible(true);
	}

	public Parent createView() {
		VBox root = new VBox();
		root.getStyleClass().add("page-container");

		VBox card = new VBox();
		card.getStyleClass().addAll("card", "form-container");
		card.setMaxWidth(400);
		card.setAlignment(Pos.CENTER);

		Label titleLabel = new Label("Welcome Back");
		titleLabel.getStyleClass().add("title");

		Label subtitleLabel = new Label("Sign in to your account");
		subtitleLabel.getStyleClass().add("subtitle");

		TextField nameField = new TextField();
		nameField.setPromptText("Username");
		nameField.getStyleClass().add("text-field");

		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Password");
		passwordField.getStyleClass().add("password-field");

		errorLabel = new Label();
		errorLabel.getStyleClass().add("error-text");
		errorLabel.setVisible(false);
		errorLabel.setWrapText(true);

		Button loginButton = new Button("Sign In");
		loginButton.getStyleClass().addAll("button", "button-primary", "button-full");
		loginButton.setMaxWidth(Double.MAX_VALUE);
		loginButton.setOnAction(e -> {
			if (onLogin != null)
				onLogin.accept(nameField.getText(), passwordField.getText());
		});

		passwordField.setOnAction(e -> loginButton.fire());

		Separator sep = new Separator();

		Button backButton = new Button("Back to Home");
		backButton.getStyleClass().addAll("button", "button-outline", "button-full");
		backButton.setMaxWidth(Double.MAX_VALUE);
		backButton.setOnAction(e -> {
			if (onBack != null)
				onBack.run();
		});

		card.getChildren().addAll(titleLabel, subtitleLabel, nameField, passwordField, errorLabel, loginButton, sep,
				backButton);

		root.getChildren().add(card);
		return root;
	}
}
