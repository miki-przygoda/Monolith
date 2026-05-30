package io.monolith.core.factories;

import io.monolith.core.*;
import io.monolith.core.models.*;
import io.monolith.services.ServiceManager;

public class ResourceFactory {
	public static final class CreationToken {
		private CreationToken() {
		}
	}

	private static final CreationToken TOKEN = new CreationToken();

	private ResourceFactory() {
	}

	public static Resource createResource(String name, AccessScope scope, UserFactory.AuthenticatedUser user) {
		Resource res = new Resource(TOKEN, name, scope, user.data().id(), "");
		ResourceRegistry.registerResource(res);
		ServiceManager.getInstance().persistResource(user, res);
		return res;
	}

	public static Resource reconstitute(String name, AccessScope scope, String ownerId, String content) {
		Resource res = new Resource(TOKEN, name, scope, ownerId, content);
		ResourceRegistry.registerReconstituted(res);
		return res;
	}
}
