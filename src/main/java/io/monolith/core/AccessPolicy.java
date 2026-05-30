package io.monolith.core;

import java.util.List;
import java.util.Optional;
import io.monolith.core.models.*;

public final class AccessPolicy {

	private AccessPolicy() {
	}

	public static <T extends Capability.Action> Optional<Capability<T>> evaluate(User user, SecureResource resource,
			Class<T> actionType) {
		return switch (user.role()) {
			case ADMIN -> grant(resource);
			case MANAGER -> evaluateManager(user, resource, actionType);
			case SUPPORT_STAFF -> evaluateSupport(user, resource, actionType);
			case CUSTOMER -> evaluateCustomer(user, resource, actionType);
		};
	}

	private static <T extends Capability.Action> Optional<Capability<T>> grant(SecureResource resource) {
		return Optional.of(Capability.create(resource.getResourceId()));
	}

	private static <T extends Capability.Action> Optional<Capability<T>> evaluateManager(User user,
			SecureResource resource, Class<T> actionType) {
		boolean isOwner = user.id().equals(resource.getOwnerId());
		AccessScope scope = resource.getScope();

		if (Capability.Write.class.isAssignableFrom(actionType)) {
			return isOwner ? grant(resource) : Optional.empty();
		}
		if (isOwner || scope == AccessScope.PUBLIC || scope == AccessScope.INTERNAL
				|| scope == AccessScope.CONFIDENTIAL) {
			return grant(resource);
		}
		return Optional.empty();
	}

	private static <T extends Capability.Action> Optional<Capability<T>> evaluateSupport(User user,
			SecureResource resource, Class<T> actionType) {
		boolean isOwner = user.id().equals(resource.getOwnerId());
		AccessScope scope = resource.getScope();

		if (Capability.Write.class.isAssignableFrom(actionType)) {
			return isOwner ? grant(resource) : Optional.empty();
		}
		if (isOwner || scope == AccessScope.PUBLIC || scope == AccessScope.INTERNAL) {
			return grant(resource);
		}
		return Optional.empty();
	}

	public static List<AccessScope> allowedCreationScopes(Role role) {
		return switch (role) {
			case ADMIN -> List.of(AccessScope.PUBLIC, AccessScope.INTERNAL, AccessScope.CONFIDENTIAL,
					AccessScope.PRIVATE, AccessScope.SYSTEM);
			case MANAGER ->
				List.of(AccessScope.PUBLIC, AccessScope.INTERNAL, AccessScope.CONFIDENTIAL, AccessScope.PRIVATE);
			case SUPPORT_STAFF -> List.of(AccessScope.PUBLIC, AccessScope.INTERNAL, AccessScope.PRIVATE);
			case CUSTOMER -> List.of(AccessScope.PRIVATE);
		};
	}

	private static <T extends Capability.Action> Optional<Capability<T>> evaluateCustomer(User user,
			SecureResource resource, Class<T> actionType) {
		boolean isOwner = user.id().equals(resource.getOwnerId());
		AccessScope scope = resource.getScope();

		if (Capability.Write.class.isAssignableFrom(actionType)) {
			return isOwner ? grant(resource) : Optional.empty();
		}
		if (isOwner || scope == AccessScope.PUBLIC) {
			return grant(resource);
		}
		return Optional.empty();
	}
}
