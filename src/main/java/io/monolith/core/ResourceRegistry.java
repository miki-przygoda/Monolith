package io.monolith.core;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.Account;
import io.monolith.core.models.Resource;
import io.monolith.core.models.SecureResource;

public class ResourceRegistry {
	private static final ConcurrentHashMap<String, SecureResource> registry = new ConcurrentHashMap<>();

	private ResourceRegistry() {
	}

	public static boolean hasValidCredentials(UserFactory.AuthenticatedUser user, SecureResource resource,
			String resourceId) {
		Optional<Capability<Capability.Read>> key = (resource != null)
				? user.getCapability(resource, Capability.Read.class)
				: Optional.empty();

		return key.isPresent() && key.get().getResourceId().equals(resourceId);
	}

	/** Registers a newly created resource and logs the creation event. */
	public static void registerResource(SecureResource resource) {
		registry.put(resource.getResourceId(), resource);
		SystemWideLogger.logResourceCreation(resource);
	}

	/**
	 * Registers a resource reconstituted from disk during startup. Logging is
	 * handled by the caller (ResourceLoaderService) so no creation event is fired
	 * here.
	 */
	public static void registerReconstituted(SecureResource resource) {
		registry.put(resource.getResourceId(), resource);
	}

	public static Optional<Resource> getResource(UserFactory.AuthenticatedUser user, String id) {
		return getResourceWithType(user, id, Resource.class);
	}

	public static Optional<Account> getAccount(UserFactory.AuthenticatedUser user, String accountId) {
		return getResourceWithType(user, accountId, Account.class);
	}

	/** Returns true if a resource with the given ID is already registered. */
	public static boolean exists(String resourceId) {
		return registry.containsKey(resourceId);
	}

	/**
	 * Returns all accounts owned by the given user without triggering access logs.
	 */
	public static List<Account> getOwnedAccounts(String userId) {
		return registry.values().stream().filter(r -> r instanceof Account && r.getOwnerId().equals(userId))
				.map(r -> (Account) r).toList();
	}

	/**
	 * Returns all Resource objects visible to the user based on role, without
	 * access logs.
	 */
	public static List<Resource> getVisibleResources(UserFactory.AuthenticatedUser user) {
		return registry.values().stream().filter(r -> r instanceof Resource).map(r -> (Resource) r)
				.filter(r -> AccessPolicy.evaluate(user.data(), r, Capability.Read.class).isPresent()).toList();
	}

	private static <T extends SecureResource> Optional<T> getResourceWithType(UserFactory.AuthenticatedUser user,
			String resourceId, Class<T> expectedType) {
		SecureResource resource = registry.get(resourceId);

		SystemWideLogger.logAccessAttempt(user.data().id(), user.data().role().toString(), resourceId, "READ",
				hasValidCredentials(user, resource, resourceId), Optional.empty());

		if (!hasValidCredentials(user, resource, resourceId)) {
			return Optional.empty();
		}
		if (expectedType.isInstance(resource)) {
			return Optional.of(expectedType.cast(resource));
		}
		return Optional.empty();
	}
}
