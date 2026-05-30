package io.monolith.core.factories;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import io.monolith.core.*;
import io.monolith.core.models.*;
import io.monolith.services.PersistenceService;
import io.monolith.services.ServiceManager;

public class UserFactory {

	private static final Set<String> RESERVED_NAMES = Set.of("system", "root", "admin");

	public sealed interface AuthenticatedUser

			permits AdminUser, ManagerUser, SupportUser, CustomerUser {

		io.monolith.core.models.User data();

		default <T extends Capability.Action> Optional<Capability<T>> getCapability(SecureResource resource,
				Class<T> actionType) {
			return AccessPolicy.evaluate(data(), resource, actionType);
		}
	}

	public static UserFactory.AuthenticatedUser reconstitute(User userData) {
		userRegistry.put(userData.id(), userData);
		return switch (userData.role()) {
			case ADMIN -> new AdminUser(userData);
			case MANAGER -> new ManagerUser(userData);
			case SUPPORT_STAFF -> new SupportUser(userData);
			case CUSTOMER -> new CustomerUser(userData);
		};
	}

	public static AuthenticatedUser getAuthenticatedUser(AdminUser authAdmin, String targetUserId) {
		// authAdmin is only used here to ensure this method can only be called by an
		// auth admin type user.
		if (authAdmin == null) {
			SystemWideLogger.logException(new Exception("Auth Admin object is null"), false);
			return null;
		}
		User userData = userRegistry.get(targetUserId);
		if (userData == null)
			return null;

		return reconstitute(userData);
	}

	public static final class AdminUser implements AuthenticatedUser {
		private final io.monolith.core.models.User data;
		private AdminUser(io.monolith.core.models.User data) {
			this.data = data;
		}

		@Override
		public io.monolith.core.models.User data() {
			return data;
		}
	}

	public static final class ManagerUser implements AuthenticatedUser {
		private final io.monolith.core.models.User data;

		private ManagerUser(io.monolith.core.models.User data) {
			this.data = data;
		}

		@Override
		public io.monolith.core.models.User data() {
			return data;
		}
	}

	public static final class SupportUser implements AuthenticatedUser {
		private final io.monolith.core.models.User data;

		private SupportUser(io.monolith.core.models.User data) {
			this.data = data;
		}

		@Override
		public io.monolith.core.models.User data() {
			return data;
		}
	}

	public static final class CustomerUser implements AuthenticatedUser {
		private final io.monolith.core.models.User data;

		private CustomerUser(io.monolith.core.models.User data) {
			this.data = data;
		}
		@Override
		public io.monolith.core.models.User data() {
			return data;
		}
	}

	private static final AtomicInteger idCounter = new AtomicInteger(1);

	public static void setCounter(int val) {
		idCounter.set(val + 1);
	}

	private static final ConcurrentHashMap<String, io.monolith.core.models.User> userRegistry = new ConcurrentHashMap<>();

	private static void assertNameNotReserved(String name) {
		if (RESERVED_NAMES.contains(name.trim().toLowerCase())) {
			throw new IllegalArgumentException("The name '" + name + "' is reserved and cannot be used for a user.");
		}
	}

	static boolean isRegistered(String id) {
		return userRegistry.containsKey(id);
	}

	public static CustomerUser createCustomer(String name) {
		try {
			assertNameNotReserved(name);
		} catch (IllegalArgumentException e) {
			SystemWideLogger.logException(e, false);
			return null;
		}
		CustomerUser user = new CustomerUser(
				new io.monolith.core.models.User(idCounter.getAndIncrement() + "-user", name, Role.CUSTOMER));
		userRegistry.put(user.data().id(), user.data());
		SystemWideLogger.logUserCreation(user);
		ServiceManager.getInstance().persistUser(new PersistenceService.PersistenceTask<>(user));
		return user;
	}

	public static SupportUser createSupport(String name) {
		try {
			assertNameNotReserved(name);
		} catch (IllegalArgumentException e) {
			SystemWideLogger.logException(e, false);
			return null;
		}
		SupportUser user = new SupportUser(new io.monolith.core.models.User(
				idCounter.getAndIncrement() + "-support", name, Role.SUPPORT_STAFF));
		userRegistry.put(user.data().id(), user.data());
		SystemWideLogger.logUserCreation(user);
		ServiceManager.getInstance().persistUser(new PersistenceService.PersistenceTask<>(user));
		return user;
	}

	public static ManagerUser createManager(String name) {
		try {
			assertNameNotReserved(name);
		} catch (IllegalArgumentException e) {
			SystemWideLogger.logException(e, false);
			return null;
		}
		ManagerUser user = new ManagerUser(
				new io.monolith.core.models.User(idCounter.getAndIncrement() + "-manager", name, Role.MANAGER));
		userRegistry.put(user.data().id(), user.data());
		SystemWideLogger.logUserCreation(user);
		ServiceManager.getInstance().persistUser(new PersistenceService.PersistenceTask<>(user));
		return user;
	}

	public static AdminUser createAdmin(String name) {
		try {
			assertNameNotReserved(name);
		} catch (IllegalArgumentException e) {
			SystemWideLogger.logException(e, false);
			return null;
		}
		AdminUser user = new AdminUser(
				new io.monolith.core.models.User(idCounter.getAndIncrement() + "-admin", name, Role.ADMIN));
		userRegistry.put(user.data().id(), user.data());
		SystemWideLogger.logUserCreation(user);
		ServiceManager.getInstance().persistUser(new PersistenceService.PersistenceTask<>(user));
		return user;
	}
}
