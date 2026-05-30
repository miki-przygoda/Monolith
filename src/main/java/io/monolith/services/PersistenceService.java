package io.monolith.services;

import java.nio.file.*;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import io.monolith.core.SystemWideLogger;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.Account;
import io.monolith.core.models.Resource;
import io.monolith.core.models.SecureResource;
import io.monolith.core.models.User;

public class PersistenceService<T extends UserFactory.AuthenticatedUser>
		implements
			MonolithService<PersistenceService.PersistenceTask<T>> {

	public record PersistenceTask<U>(U data) {
	}

	private final BlockingQueue<PersistenceTask<T>> storageQueue = new LinkedBlockingQueue<>();
	private volatile boolean running = true;

	@Override
	public void submitTask(PersistenceTask<T> task) {
		storageQueue.add(task);
	}

	@Override
	public void run() {
		while (running || !storageQueue.isEmpty()) {
			try {
				PersistenceTask<T> task = storageQueue.take();
				saveUserToDisk(task);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				break;
			}
		}
	}

	private void saveUserToDisk(PersistenceTask<T> task) {
		T authUser = task.data();
		User user = authUser.data();
		try {
			Path userPath = Paths.get("data", user.role().toString(), user.id());
			Files.createDirectories(userPath);

			String json = String.format("{\"id\":\"%s\", \"name\":\"%s\", \"role\":\"%s\"}", user.id(), user.name(),
					user.role());

			Files.writeString(userPath.resolve("profile.json"), json, StandardOpenOption.CREATE,
					StandardOpenOption.TRUNCATE_EXISTING);

			SystemWideLogger.logUserPersistence(authUser, Optional.empty());

		} catch (Exception e) {
			SystemWideLogger.logUserPersistence(authUser, Optional.of(e));
		}
	}

	public void saveResourceToDisk(T authUser, SecureResource resource) {
		User user = authUser.data();
		try {
			Path resourcePath = Paths.get("data", user.role().toString(), user.id(), "resources",
					resource.getResourceId());
			Files.createDirectories(resourcePath);

			String json;
			if (resource instanceof Account account) {
				json = String.format(
						"{\"resourceId\":\"%s\", \"ownerId\":\"%s\", \"type\":\"%s\", \"scope\":\"%s\", \"balance\":\"%.2f\"}",
						resource.getResourceId(), resource.getOwnerId(), resource.getResourceType(),
						resource.getScope(), account.rawBalance());
			} else if (resource instanceof Resource res) {
				json = String.format(
						"{\"resourceId\":\"%s\", \"ownerId\":\"%s\", \"type\":\"%s\", \"scope\":\"%s\", \"name\":\"%s\", \"content\":\"%s\"}",
						resource.getResourceId(), resource.getOwnerId(), resource.getResourceType(),
						resource.getScope(), res.name(), res.rawContent());
			} else {
				json = String.format("{\"resourceId\":\"%s\", \"ownerId\":\"%s\", \"type\":\"%s\", \"scope\":\"%s\"}",
						resource.getResourceId(), resource.getOwnerId(), resource.getResourceType(),
						resource.getScope());
			}

			Files.writeString(resourcePath.resolve("resource.json"), json, StandardOpenOption.CREATE,
					StandardOpenOption.TRUNCATE_EXISTING);

			SystemWideLogger.logResourcePersistence(authUser, resource, Optional.empty());

		} catch (Exception e) {
			SystemWideLogger.logResourcePersistence(authUser, resource, Optional.of(e));
		}
	}

	@Override
	public void shutdown() {
		this.running = false;
	}
}
