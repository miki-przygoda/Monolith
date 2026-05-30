package io.monolith.core;

import static io.monolith.core.ResourceRegistry.hasValidCredentials;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.*;

public class SystemWideLogger {
	private static final Logger logger = LoggerFactory.getLogger(SystemWideLogger.class);
	private SystemWideLogger() {
	}

	public static void logException(Exception e, boolean debugging) {
		if (debugging) {
			logger.error(e.getMessage(), e);
		} else {
			logger.error(e.getMessage());
		}
	}

	public static void logUserCreation(UserFactory.AuthenticatedUser user) {
		String logMessage = String.format("User Created - ID: %s, Name: %s, Role: %s", user.data().id(),
				user.data().name(), user.data().role());
		logger.info(logMessage);
	}

	public static void logResourceCreation(SecureResource resource) {
		String logMessage = String.format("Resource Created - Type: %s, ID: %s, Owner ID: %s, Scope: %s",
				resource.getResourceType(), resource.getResourceId(), resource.getOwnerId(), resource.getScope());
		logger.info(logMessage);
	}

	public static void logUserPersistence(UserFactory.AuthenticatedUser user, Optional<Exception> e) {
		if (e.isPresent()) {
			String logMessage = String.format("User Persistence FAILED - Initiator: SYSTEM, Target: %s, Error: %s",
					user.data().id(), e.get().getMessage());
			logger.error(logMessage);
		} else {
			String logMessage = String.format("User Persistence SUCCESS - Initiator: SYSTEM, Target: %s, Role: %s",
					user.data().id(), user.data().role());
			logger.info(logMessage);
		}
	}

	public static void logResourcePersistence(UserFactory.AuthenticatedUser user, SecureResource resource,
			Optional<Exception> e) {
		if (e.isPresent()) {
			String logMessage = String.format("Resource Persistence FAILED - Initiator: %s, Target: %s, Error: %s",
					user.data().id(), resource.getResourceId(), e.get().getMessage());
			logger.error(logMessage);
		} else {
			String logMessage = String.format("Resource Persistence SUCCESS - Initiator: %s, Target: %s",
					user.data().id(), resource.getResourceId());
			logger.info(logMessage);
		}
	}

	public static void logAccessAttempt(String userId, String role, String resourceId, String action,
			boolean hasValidCredentials, Optional<String> value) {

		String result = hasValidCredentials ? "ALLOW" : "REFUSE";

		String logMessage = String.format("ID: %s, Role: %s, Resource: %s%s, Action: %s, %s", userId, role, resourceId,
				value.map(v -> ", Value: " + v).orElse(""), action, result);

		if (hasValidCredentials) {
			logger.info(logMessage);
		} else {
			logger.warn(logMessage);
		}
	}

	public static void logResourceLoad(SecureResource resource, Optional<Exception> e) {
		if (e.isPresent()) {
			String logMessage = String.format("Resource Load FAILED - Type: %s, ID: %s, Error: %s",
					resource.getResourceType(), resource.getResourceId(), e.get().getMessage());
			logger.error(logMessage);
		} else {
			String logMessage = String.format("Resource Load SUCCESS - Type: %s, ID: %s, Owner: %s, Scope: %s",
					resource.getResourceType(), resource.getResourceId(), resource.getOwnerId(), resource.getScope());
			logger.info(logMessage);
		}
	}

	public static void logResourceLoadFailure(String path, Exception e) {
		logger.error("Resource Load FAILED - Path: {}, Error: {}", path, e.getMessage());
	}

	public static void logLoginAttempt(String username, boolean success) {
		String logMessage = String.format("Login %s - User: %s", success ? "SUCCESS" : "FAILED", username);
		if (success) {
			logger.info(logMessage);
		} else {
			logger.warn(logMessage);
		}
	}

	public static void getResource(UserFactory.AuthenticatedUser user, SecureResource resource) {
		logAccessAttempt(user.data().id(), (user.data().role()).toString(), resource.getResourceId(), "READ",
				hasValidCredentials(user, resource, resource.getResourceId()), Optional.empty());
	}

	public static void setResource(UserFactory.AuthenticatedUser user, SecureResource resource, String value) {
		boolean canWrite = user.getCapability(resource, Capability.Write.class)
				.map(k -> k.getResourceId().equals(resource.getResourceId())).orElse(false);
		logAccessAttempt(user.data().id(), user.data().role().toString(), resource.getResourceId(), "WRITE", canWrite,
				Optional.of(value));
	}

}
