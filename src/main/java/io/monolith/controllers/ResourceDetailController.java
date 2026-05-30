package io.monolith.controllers;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import io.monolith.core.Capability;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.Resource;
import io.monolith.services.ServiceManager;
import io.monolith.views.ResourceDetailPage;

public class ResourceDetailController {

	private final Stage stage;
	private final String cssUrl;
	private final UserFactory.AuthenticatedUser user;
	private final Resource resource;
	private final Runnable onBack;

	private ResourceDetailPage page;

	public ResourceDetailController(Stage stage, String cssUrl, UserFactory.AuthenticatedUser user, Resource resource,
			Runnable onBack) {
		this.stage = stage;
		this.cssUrl = cssUrl;
		this.user = user;
		this.resource = resource;
		this.onBack = onBack;
	}

	public void show() {
		String content = resource.getContent(user).getOrDefault("");
		boolean canWrite = user.getCapability(resource, Capability.Write.class).isPresent();

		page = new ResourceDetailPage(user, resource, content, canWrite);
		page.setOnBack(onBack);
		page.setOnSave(this::handleSave);
		setScene(page.createView());
	}

	private void handleSave(String content) {
		var result = resource.setContent(user, content);
		if (result.isAllowed()) {
			ServiceManager.getInstance().persistResource(user, resource);
			if (onBack != null)
				onBack.run();
		} else {
			page.showError(
					"Access denied — you do not have write permission on this resource. This attempt has been logged.");
		}
	}

	private void setScene(Parent root) {
		Scene scene = new Scene(root, 1000, 700);
		scene.getStylesheets().add(cssUrl);
		stage.setScene(scene);
	}
}
