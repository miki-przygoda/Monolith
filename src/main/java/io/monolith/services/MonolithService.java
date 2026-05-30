package io.monolith.services;

public interface MonolithService<T> extends Runnable {
	void submitTask(T task);
	void shutdown();
}
