package io.monolith.core;

public final class Capability<T extends Capability.Action> {
	private final String resourceId;

	private Capability(String resourceId) {
		this.resourceId = resourceId;
	}

	static <T extends Action> Capability<T> create(String id) {
		return new Capability<>(id);
	}

	public String getResourceId() {
		return resourceId;
	}

	public interface Action {
	}

	public interface Read extends Action {
	}

	public interface Write extends Read {
	}
}
