package io.monolith.services;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.SecureResource;

public class ServiceManager {
	private static ServiceManager instance;

	private final PersistenceService persistenceService;
	private final ExecutorService executor;

	private ServiceManager() {
		this.persistenceService = new PersistenceService();
		this.executor = Executors.newSingleThreadExecutor();
		executor.execute(persistenceService);
	}

	public static synchronized ServiceManager getInstance() {
		if (instance == null) {
			instance = new ServiceManager();
		}
		return instance;
	}

	public void persistUser(PersistenceService.PersistenceTask task) {
		persistenceService.submitTask(task);
	}

	@SuppressWarnings("unchecked")
	public void persistResource(UserFactory.AuthenticatedUser user, SecureResource resource) {
		persistenceService.saveResourceToDisk(user, resource);
	}

	public void shutdown() {
		persistenceService.shutdown();
		executor.shutdown();
		try {
			if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
				executor.shutdownNow();
			}
		} catch (InterruptedException e) {
			executor.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}
}
