package io.monolith.core.models;

import io.monolith.core.AccessResult;
import io.monolith.core.Capability;
import io.monolith.core.SystemWideLogger;
import io.monolith.core.factories.ResourceFactory;
import io.monolith.core.factories.UserFactory;

public class Resource implements SecureResource {
	private final String name;
	private final AccessScope scope;
	private final String ownerId;
	private String content;

	public Resource(ResourceFactory.CreationToken token, String name, AccessScope scope, String ownerId,
			String content) {
		if (token == null) {
			throw new SecurityException("Direct Resource construction not allowed");
		}
		this.name = name;
		this.scope = scope;
		this.ownerId = ownerId;
		this.content = content;
	}

	public String name() {
		return name;
	}

	public String rawContent() {
		return content;
	}

	@Override
	public String getResourceId() {
		return ownerId + "_" + name;
	}

	@Override
	public String getOwnerId() {
		return ownerId;
	}

	@Override
	public AccessScope getScope() {
		return scope;
	}

	public AccessResult<String> getContent(UserFactory.AuthenticatedUser user) {
		var keyOpt = user.getCapability(this, Capability.Read.class);
		if (keyOpt.isEmpty() || !keyOpt.get().getResourceId().equals(this.getResourceId())) {
			SystemWideLogger.getResource(user, this);
			return AccessResult.deny("Unauthorized read on resource " + getResourceId());
		}
		SystemWideLogger.getResource(user, this);
		return AccessResult.allow(this.content);
	}

	public AccessResult<Boolean> setContent(UserFactory.AuthenticatedUser user, String content) {
		var keyOpt = user.getCapability(this, Capability.Write.class);
		if (keyOpt.isEmpty() || !keyOpt.get().getResourceId().equals(this.getResourceId())) {
			SystemWideLogger.setResource(user, this, content);
			return AccessResult.deny("Unauthorized write on resource " + getResourceId());
		}
		this.content = content;
		SystemWideLogger.setResource(user, this, content);
		return AccessResult.allow(true);
	}
}
