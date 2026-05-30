package io.monolith.core.models;

import java.util.Optional;
import io.monolith.core.Capability;
import io.monolith.core.factories.UserFactory;

public interface SecureResource {
	String getResourceId();

	String getOwnerId();

	AccessScope getScope();

	default String getResourceType() {
		return "Resource";
	}

	default Object getOrAppendValue(UserFactory.AuthenticatedUser user, Optional<Double> value) {
		if (user.getCapability(this, Capability.Read.class).isEmpty()) {
			return null;
		}
		if (value.isPresent()) {
			return switch (getResourceType()) {
				case "Resource" -> ((Resource) this).setContent(user, value.get().toString());
				case "Account" -> ((Account) this).setBalance(user, value.get());
				default -> null;
			};
		}
		return switch (getResourceType()) {
			case "Resource" -> ((Resource) this).getContent(user);
			case "Account" -> ((Account) this).getBalance(user);
			default -> null;
		};
	}
}
