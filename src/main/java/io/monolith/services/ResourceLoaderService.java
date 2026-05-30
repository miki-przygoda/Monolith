package io.monolith.services;

import static io.monolith.services.AuthService.getString;

import java.io.IOException;
import java.nio.file.*;
import io.monolith.core.SystemWideLogger;
import io.monolith.core.factories.AccountFactory;
import io.monolith.core.factories.ResourceFactory;
import io.monolith.core.models.AccessScope;
import io.monolith.core.models.Account;
import io.monolith.core.models.Resource;

/**
 * Scans the data directory on startup and reconstitutes all persisted Account
 * and Resource objects into the ResourceRegistry. Mirrors
 * AuthService.loadExistingUsers() for the resource layer.
 */
public class ResourceLoaderService {

	private ResourceLoaderService() {
	}

	public static void loadAllResources() {
		Path dataRoot = Paths.get("data");
		if (!Files.exists(dataRoot))
			return;

		try {
			Files.walk(dataRoot, 5).filter(p -> p.getFileName().toString().equals("resource.json"))
					.forEach(ResourceLoaderService::loadResource);
		} catch (IOException e) {
			SystemWideLogger.logException(e, false);
		}
	}

	private static void loadResource(Path path) {
		try {
			String content = Files.readString(path);
			String resourceId = extractValue(content, "resourceId");
			String ownerId = extractValue(content, "ownerId");
			String type = extractValue(content, "type");
			String scopeStr = extractValue(content, "scope");

			if (resourceId == null || ownerId == null || type == null || scopeStr == null)
				return;

			AccessScope scope = AccessScope.valueOf(scopeStr);

			if ("Account".equals(type)) {
				String balanceStr = extractValue(content, "balance");
				double balance = 0.0;
				if (balanceStr != null) {
					try {
						balance = Double.parseDouble(balanceStr);
					} catch (NumberFormatException ignored) {
					}
				}
				Account account = AccountFactory.reconstitute(resourceId, ownerId, balance);
				syncAccountMatrix(resourceId, ownerId);
				SystemWideLogger.logResourceLoad(account, java.util.Optional.empty());

			} else if ("Resource".equals(type)) {
				String name = extractValue(content, "name");
				String resourceContent = extractValue(content, "content");
				if (name == null)
					name = resourceId;
				if (resourceContent == null)
					resourceContent = "";
				Resource resource = ResourceFactory.reconstitute(name, scope, ownerId, resourceContent);
				SystemWideLogger.logResourceLoad(resource, java.util.Optional.empty());
			}

		} catch (Exception e) {
			SystemWideLogger.logResourceLoadFailure(path.toString(), e);
		}
	}

	/**
	 * Parses the account index from the account ID (e.g. "1-user_3" → 3) and syncs
	 * AccountFactory's per-user counter so new accounts don't collide.
	 */
	private static void syncAccountMatrix(String accountId, String ownerId) {
		int lastUnderscore = accountId.lastIndexOf('_');
		if (lastUnderscore == -1)
			return;
		try {
			int index = Integer.parseInt(accountId.substring(lastUnderscore + 1));
			AccountFactory.syncMatrix(ownerId, index);
		} catch (NumberFormatException ignored) {
		}
	}

	private static String extractValue(String json, String key) {
		return getString(json, key);
	}
}
