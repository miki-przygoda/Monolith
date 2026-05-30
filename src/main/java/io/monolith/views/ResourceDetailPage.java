package io.monolith.views;

import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.AccessScope;
import io.monolith.core.models.Resource;

public class ResourceDetailPage {

	private final UserFactory.AuthenticatedUser user;
	private final Resource resource;
	private final String initialContent;
	private final boolean canWrite;

	private Runnable onBack;
	private Consumer<String> onSave;
	private Label statusLabel;

	public ResourceDetailPage(UserFactory.AuthenticatedUser user, Resource resource, String initialContent,
			boolean canWrite) {
		this.user = user;
		this.resource = resource;
		this.initialContent = initialContent;
		this.canWrite = canWrite;
	}

	public void setOnBack(Runnable handler) {
		this.onBack = handler;
	}

	public void setOnSave(Consumer<String> handler) {
		this.onSave = handler;
	}

	public void showError(String message) {
		if (statusLabel != null) {
			statusLabel.getStyleClass().removeAll("text-success");
			statusLabel.getStyleClass().add("error-text");
			statusLabel.setText(message);
			statusLabel.setVisible(true);
			statusLabel.setManaged(true);
		}
	}

	public void showSuccess(String message) {
		if (statusLabel != null) {
			statusLabel.getStyleClass().removeAll("error-text");
			statusLabel.getStyleClass().add("text-success");
			statusLabel.setText(message);
			statusLabel.setVisible(true);
			statusLabel.setManaged(true);
		}
	}

	public Parent createView() {
		VBox root = new VBox(16);
		root.setPadding(new Insets(24));
		root.setStyle("-fx-background-color: -fx-background-light;");

		VBox contentCard = buildContentCard();
		VBox.setVgrow(contentCard, Priority.ALWAYS);

		root.getChildren().addAll(buildHeader(), buildDetailsCard(), contentCard);
		return root;
	}

	private HBox buildHeader() {
		HBox header = new HBox(16);
		header.getStyleClass().add("card");
		header.setPadding(new Insets(16, 24, 16, 24));
		header.setAlignment(Pos.CENTER_LEFT);

		Button backBtn = new Button("← Back");
		backBtn.getStyleClass().addAll("button", "button-outline");
		backBtn.setOnAction(e -> {
			if (onBack != null)
				onBack.run();
		});

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);

		Label nameLabel = new Label(resource.name());
		nameLabel.getStyleClass().add("subtitle");

		Region spacer2 = new Region();
		HBox.setHgrow(spacer2, Priority.ALWAYS);

		Label scopeBadge = new Label(resource.getScope().toString());
		scopeBadge.getStyleClass().addAll("subtitle", scopeStyle(resource.getScope()));

		header.getChildren().addAll(backBtn, spacer, nameLabel, spacer2, scopeBadge);
		return header;
	}

	private VBox buildDetailsCard() {
		VBox card = new VBox(8);
		card.getStyleClass().add("card");

		Label title = new Label("Details");
		title.getStyleClass().add("subtitle");

		card.getChildren().addAll(title, new Separator(), detailRow("ID", resource.getResourceId()),
				detailRow("Owner", resource.getOwnerId()), detailRow("Scope", resource.getScope().toString()),
				detailRow("Type", resource.getResourceType()));
		return card;
	}

	private HBox detailRow(String label, String value) {
		HBox row = new HBox(12);
		row.setAlignment(Pos.CENTER_LEFT);
		row.setPadding(new Insets(3, 0, 3, 0));

		Label labelNode = new Label(label + ":");
		labelNode.getStyleClass().addAll("helper-text", "text-medium");
		labelNode.setPrefWidth(60);

		Label valueNode = new Label(value);
		valueNode.getStyleClass().addAll("description", "text-dark");

		row.getChildren().addAll(labelNode, valueNode);
		return row;
	}

	private VBox buildContentCard() {
		VBox card = new VBox(10);
		card.getStyleClass().add("card");

		Label title = new Label("Content");
		title.getStyleClass().add("subtitle");

		TextArea contentArea = new TextArea(initialContent);
		contentArea.setPromptText("Resource content...");
		contentArea.setWrapText(true);
		contentArea.setMaxWidth(Double.MAX_VALUE);
		contentArea.setMaxHeight(Double.MAX_VALUE);
		VBox.setVgrow(contentArea, Priority.ALWAYS);

		statusLabel = new Label();
		statusLabel.setVisible(false);
		statusLabel.setManaged(false);
		statusLabel.setWrapText(true);

		if (!canWrite) {
			Label hint = new Label("You have read-only access to this resource. Saving will be denied.");
			hint.getStyleClass().addAll("helper-text", "text-medium");
			card.getChildren().addAll(title, new Separator(), hint, contentArea);
		} else {
			card.getChildren().addAll(title, new Separator(), contentArea);
		}

		Button saveBtn = new Button("Save Changes");
		saveBtn.getStyleClass().addAll("button", "button-primary");
		saveBtn.setOnAction(e -> {
			statusLabel.setVisible(false);
			statusLabel.setManaged(false);
			if (onSave != null)
				onSave.accept(contentArea.getText());
		});

		card.getChildren().addAll(statusLabel, saveBtn);
		return card;
	}

	private String scopeStyle(AccessScope scope) {
		return switch (scope) {
			case PUBLIC -> "text-success";
			case INTERNAL -> "text-primary";
			case CONFIDENTIAL, SYSTEM -> "text-danger";
			case PRIVATE -> "text-medium";
		};
	}
}
