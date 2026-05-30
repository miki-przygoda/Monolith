package io.monolith.views;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.ScrollPane.ScrollBarPolicy;
import javafx.scene.layout.*;
import io.monolith.core.AccessPolicy;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.AccessScope;
import io.monolith.core.models.Account;
import io.monolith.core.models.Resource;

public class DashboardPage {

	private final UserFactory.AuthenticatedUser user;
	private final List<Account> accounts;
	private final List<Resource> resources;

	private Runnable onLogout;
	private Runnable onCreateAccount;
	private BiFunction<String, AccessScope, String> onCreateResource;
	private BiConsumer<Account, Double> onAddBalance;
	private Consumer<Resource> onViewResource;

	public DashboardPage(UserFactory.AuthenticatedUser user, List<Account> accounts, List<Resource> resources) {
		this.user = user;
		this.accounts = accounts;
		this.resources = resources;
	}

	public void setOnLogout(Runnable handler) {
		this.onLogout = handler;
	}

	public void setOnCreateAccount(Runnable handler) {
		this.onCreateAccount = handler;
	}

	public void setOnCreateResource(BiFunction<String, AccessScope, String> handler) {
		this.onCreateResource = handler;
	}

	public void setOnAddBalance(BiConsumer<Account, Double> handler) {
		this.onAddBalance = handler;
	}

	public void setOnViewResource(Consumer<Resource> handler) {
		this.onViewResource = handler;
	}

	public Parent createView() {
		VBox root = new VBox(16);
		root.setPadding(new Insets(24));
		root.setStyle("-fx-background-color: -fx-background-light;");

		HBox content = buildContent();
		VBox.setVgrow(content, Priority.ALWAYS);

		root.getChildren().addAll(buildHeader(), content);
		return root;
	}

	private HBox buildHeader() {
		HBox header = new HBox();
		header.getStyleClass().add("card");
		header.setPadding(new Insets(16, 24, 16, 24));
		header.setAlignment(Pos.CENTER_LEFT);

		VBox userInfo = new VBox(4);
		Label nameLabel = new Label("Welcome, " + user.data().name() + "!");
		nameLabel.getStyleClass().add("subtitle");
		Label roleLabel = new Label(formatRole(user.data().role().toString()) + "  ·  ID: " + user.data().id());
		roleLabel.getStyleClass().add("description");
		userInfo.getChildren().addAll(nameLabel, roleLabel);

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);

		Button logoutBtn = new Button("Log Out");
		logoutBtn.getStyleClass().addAll("button", "button-danger");
		logoutBtn.setOnAction(e -> {
			if (onLogout != null)
				onLogout.run();
		});

		header.getChildren().addAll(userInfo, spacer, logoutBtn);
		return header;
	}

	private HBox buildContent() {
		HBox content = new HBox(16);
		content.setFillHeight(true);

		VBox accountsPanel = buildAccountsPanel();
		VBox resourcesPanel = buildResourcesPanel();
		HBox.setHgrow(accountsPanel, Priority.ALWAYS);
		HBox.setHgrow(resourcesPanel, Priority.ALWAYS);

		content.getChildren().addAll(accountsPanel, resourcesPanel);
		return content;
	}

	// ── Accounts panel ───────────────────────────────────────────────────────

	private VBox buildAccountsPanel() {
		VBox panel = new VBox(10);
		panel.getStyleClass().add("card");
		panel.setPadding(new Insets(20));

		Label title = new Label("Bank Accounts");
		title.getStyleClass().add("subtitle");
		panel.getChildren().addAll(title, new Separator());

		VBox listBox = new VBox(0);
		if (accounts.isEmpty()) {
			Label empty = new Label("No accounts yet.");
			empty.getStyleClass().add("description");
			listBox.getChildren().add(empty);
		} else {
			for (Account account : accounts) {
				listBox.getChildren().add(buildAccountRow(account));
			}
		}

		ScrollPane scroll = new ScrollPane(listBox);
		scroll.setFitToWidth(true);
		scroll.setHbarPolicy(ScrollBarPolicy.NEVER);
		scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
		VBox.setVgrow(scroll, Priority.ALWAYS);

		Button createBtn = new Button("+ Open New Account");
		createBtn.getStyleClass().addAll("button", "button-secondary", "button-full");
		createBtn.setOnAction(e -> {
			if (onCreateAccount != null)
				onCreateAccount.run();
		});

		panel.getChildren().addAll(scroll, new Separator(), createBtn);
		return panel;
	}

	private VBox buildAccountRow(Account account) {
		VBox wrapper = new VBox(0);

		// ── Row header ──────────────────────────────────────────────────────
		HBox row = new HBox();
		row.getStyleClass().add("resource-row");
		row.setAlignment(Pos.CENTER_LEFT);

		VBox info = new VBox(2);
		Label idLabel = new Label(account.getResourceId());
		idLabel.getStyleClass().addAll("description", "text-dark");
		double balance = account.getBalance(user).getOrDefault(0.0);
		Label balanceLabel = new Label(String.format("£%.2f", balance));
		balanceLabel.getStyleClass().add("description");
		info.getChildren().addAll(idLabel, balanceLabel);

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);

		Label badge = new Label("PRIVATE");
		badge.getStyleClass().addAll("helper-text", "text-medium");

		row.getChildren().addAll(info, spacer, badge);

		// ── Add Funds form ───────────────────────────────────────────────────
		HBox fundsRow = new HBox(8);
		fundsRow.setAlignment(Pos.CENTER_LEFT);
		fundsRow.setPadding(new Insets(4, 4, 6, 4));

		TextField amountField = new TextField();
		amountField.setPromptText("Amount (£)");
		amountField.setPrefWidth(130);
		amountField.getStyleClass().add("text-field");

		Label fundsError = new Label();
		fundsError.getStyleClass().add("error-text");
		fundsError.setPadding(new Insets(0, 0, 4, 4));
		fundsError.setVisible(false);
		fundsError.setManaged(false);

		Button addBtn = new Button("Add Funds");
		addBtn.getStyleClass().addAll("button", "button-small", "button-secondary");
		addBtn.setOnAction(e -> {
			String raw = amountField.getText().trim();
			try {
				double amount = Double.parseDouble(raw);
				if (amount <= 0) {
					fundsError.setText("Amount must be positive.");
					fundsError.setVisible(true);
					fundsError.setManaged(true);
					amountField.getStyleClass().add("error");
					return;
				}
				fundsError.setVisible(false);
				fundsError.setManaged(false);
				amountField.getStyleClass().remove("error");
				if (onAddBalance != null)
					onAddBalance.accept(account, amount);
			} catch (NumberFormatException ex) {
				fundsError.setText("\"" + raw + "\" is not a valid amount.");
				fundsError.setVisible(true);
				fundsError.setManaged(true);
				amountField.getStyleClass().add("error");
			}
		});

		fundsRow.getChildren().addAll(amountField, addBtn);
		wrapper.getChildren().addAll(row, fundsRow, fundsError);
		return wrapper;
	}

	// ── Resources panel ──────────────────────────────────────────────────────

	private VBox buildResourcesPanel() {
		VBox panel = new VBox(10);
		panel.getStyleClass().add("card");
		panel.setPadding(new Insets(20));

		Label title = new Label("Resources");
		title.getStyleClass().add("subtitle");

		Label noteLabel = new Label(visibilityNote());
		noteLabel.getStyleClass().add("helper-text");

		panel.getChildren().addAll(title, noteLabel, new Separator());

		VBox listBox = new VBox(0);
		if (resources.isEmpty()) {
			Label empty = new Label("No visible resources.");
			empty.getStyleClass().add("description");
			listBox.getChildren().add(empty);
		} else {
			for (Resource resource : resources) {
				listBox.getChildren().add(buildResourceRow(resource));
			}
		}

		ScrollPane scroll = new ScrollPane(listBox);
		scroll.setFitToWidth(true);
		scroll.setHbarPolicy(ScrollBarPolicy.NEVER);
		scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
		VBox.setVgrow(scroll, Priority.ALWAYS);

		panel.getChildren().addAll(scroll, new Separator(), buildCreateResourceForm());
		return panel;
	}

	private HBox buildResourceRow(Resource resource) {
		boolean isOwn = resource.getOwnerId().equals(user.data().id());

		HBox row = new HBox(8);
		row.getStyleClass().add("resource-row");
		row.setAlignment(Pos.CENTER_LEFT);
		row.setStyle("-fx-cursor: hand;");

		VBox info = new VBox(2);
		Label nameLabel = new Label(resource.name());
		nameLabel.getStyleClass().addAll("description", "text-dark");
		if (!isOwn) {
			Label ownerLabel = new Label("Owner: " + resource.getOwnerId());
			ownerLabel.getStyleClass().add("helper-text");
			info.getChildren().addAll(nameLabel, ownerLabel);
		} else {
			info.getChildren().add(nameLabel);
		}

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);

		Label badge = new Label(resource.getScope().toString());
		badge.getStyleClass().addAll("helper-text", scopeStyle(resource.getScope()));

		Label arrow = new Label("›");
		arrow.getStyleClass().add("text-medium");

		row.getChildren().addAll(info, spacer, badge, arrow);
		row.setOnMouseClicked(e -> {
			if (onViewResource != null)
				onViewResource.accept(resource);
		});

		return row;
	}

	private VBox buildCreateResourceForm() {
		VBox form = new VBox(8);

		Label formTitle = new Label("Create New Resource");
		formTitle.getStyleClass().add("helper-text");

		TextField nameField = new TextField();
		nameField.setPromptText("Resource name");
		nameField.getStyleClass().add("text-field");
		nameField.setMaxWidth(Double.MAX_VALUE);

		List<AccessScope> allowed = AccessPolicy.allowedCreationScopes(user.data().role());
		ComboBox<AccessScope> scopeBox = new ComboBox<>();
		scopeBox.getItems().addAll(allowed);
		scopeBox.setValue(allowed.get(0));
		scopeBox.getStyleClass().add("combo-box");
		scopeBox.setStyle("-fx-min-width: 0;");
		scopeBox.setMaxWidth(Region.USE_PREF_SIZE);
		scopeBox.setMinWidth(Region.USE_PREF_SIZE);

		Label errorLabel = new Label();
		errorLabel.getStyleClass().add("error-text");
		errorLabel.setVisible(false);
		errorLabel.setManaged(false);

		Button createBtn = new Button("Create Resource");
		createBtn.getStyleClass().addAll("button", "button-primary", "button-full");
		createBtn.setOnAction(e -> {
			String name = nameField.getText();
			if (name == null || name.isBlank()) {
				errorLabel.setText("Resource name cannot be empty.");
				errorLabel.setVisible(true);
				errorLabel.setManaged(true);
				return;
			}
			if (onCreateResource != null) {
				String error = onCreateResource.apply(name, scopeBox.getValue());
				if (error != null) {
					errorLabel.setText(error);
					errorLabel.setVisible(true);
					errorLabel.setManaged(true);
					return;
				}
			}
			errorLabel.setVisible(false);
			errorLabel.setManaged(false);
		});

		form.getChildren().addAll(formTitle, nameField, scopeBox, errorLabel, createBtn);
		return form;
	}

	// ── Helpers ───────────────────────────────────────────────────────────────

	private String visibilityNote() {
		return switch (user.data().role()) {
			case ADMIN -> "Viewing all resources (Administrator)";
			case MANAGER -> "Viewing PUBLIC, INTERNAL, CONFIDENTIAL + owned";
			case SUPPORT_STAFF -> "Viewing PUBLIC, INTERNAL + owned";
			case CUSTOMER -> "Viewing PUBLIC + owned";
		};
	}

	private String scopeStyle(AccessScope scope) {
		return switch (scope) {
			case PUBLIC -> "text-success";
			case INTERNAL -> "text-primary";
			case CONFIDENTIAL, SYSTEM -> "text-danger";
			case PRIVATE -> "text-medium";
		};
	}

	private String formatRole(String role) {
		return switch (role) {
			case "CUSTOMER" -> "Customer";
			case "MANAGER" -> "Manager";
			case "SUPPORT_STAFF" -> "Support Staff";
			case "ADMIN" -> "Administrator";
			default -> role;
		};
	}
}
