package io.monolith.views;

import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import io.monolith.views.RegisterPage.TriConsumer;

public class RegisterPage {

	@FunctionalInterface
	public interface TriConsumer {
		void accept(String name, String password, String confirmPassword);
	}

	private TriConsumer onRegister;
	private Runnable onBack;
	private Label errorLabel;

	public void setOnRegister(TriConsumer handler) {
		this.onRegister = handler;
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

		Label titleLabel = new Label("Create Account");
		titleLabel.getStyleClass().add("title");

		Label subtitleLabel = new Label("Join Monolith Banking today");
		subtitleLabel.getStyleClass().add("subtitle");

		TextField nameField = new TextField();
		nameField.setPromptText("Choose a username");
		nameField.getStyleClass().add("text-field");

		PasswordField passwordField = new PasswordField();
		passwordField.setPromptText("Create a password");
		passwordField.getStyleClass().add("password-field");

		Label passwordHint = new Label("Minimum 6 characters");
		passwordHint.getStyleClass().add("helper-text");

		PasswordField confirmField = new PasswordField();
		confirmField.setPromptText("Confirm password");
		confirmField.getStyleClass().add("password-field");

		errorLabel = new Label();
		errorLabel.getStyleClass().add("error-text");
		errorLabel.setVisible(false);
		errorLabel.setWrapText(true);

		Button registerButton = new Button("Create Account");
		registerButton.getStyleClass().addAll("button", "button-secondary", "button-full");
		registerButton.setMaxWidth(Double.MAX_VALUE);
		registerButton.setOnAction(e -> {
			if (onRegister != null)
				onRegister.accept(nameField.getText(), passwordField.getText(), confirmField.getText());
		});

		Separator sep = new Separator();

		Button backButton = new Button("Back to Home");
		backButton.getStyleClass().addAll("button", "button-outline", "button-full");
		backButton.setMaxWidth(Double.MAX_VALUE);
		backButton.setOnAction(e -> {
			if (onBack != null)
				onBack.run();
		});

		card.getChildren().addAll(titleLabel, subtitleLabel, nameField, passwordField, passwordHint, confirmField,
				errorLabel, registerButton, sep, backButton);

		root.getChildren().add(card);
		return root;
	}
}
