package io.monolith.core;

import java.util.function.Function;

public sealed interface AccessResult<T> permits AccessResult.Allowed, AccessResult.Denied {

	record Allowed<T>(T value) implements AccessResult<T> {
	}

	record Denied<T>(String reason) implements AccessResult<T> {
	}

	static <T> AccessResult<T> allow(T value) {
		return new Allowed<>(value);
	}

	static <T> AccessResult<T> deny(String reason) {
		return new Denied<>(reason);
	}

	default boolean isAllowed() {
		return this instanceof Allowed<?>;
	}

	default boolean isDenied() {
		return this instanceof Denied<?>;
	}

	@SuppressWarnings("unchecked")
	default T getOrDefault(T fallback) {
		return this instanceof Allowed<?>(Object value) ? (T) value : fallback;
	}

	@SuppressWarnings("unchecked")
	default <U> AccessResult<U> map(Function<? super T, ? extends U> mapper) {
		if (this instanceof Allowed<?>(Object value)) {
			return AccessResult.allow(mapper.apply((T) value));
		}
		return AccessResult.deny(((Denied<?>) this).reason());
	}

	@SuppressWarnings("unchecked")
	default <U> AccessResult<U> flatMap(Function<? super T, ? extends AccessResult<U>> mapper) {
		if (this instanceof Allowed<?>(Object value)) {
			return mapper.apply((T) value);
		}
		return AccessResult.deny(((Denied<?>) this).reason());
	}
}
