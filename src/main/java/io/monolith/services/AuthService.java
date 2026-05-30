package io.monolith.services;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import io.monolith.core.SystemWideLogger;
import io.monolith.core.factories.UserFactory;
import io.monolith.core.models.Role;
import io.monolith.core.models.User;

public class AuthService {

	private record UserIndex(String userId, Role role) {
	}

	// Maps lowercase username -> userId + role for fast login lookup
	private static final ConcurrentHashMap<String, UserIndex> nameIndex = new ConcurrentHashMap<>();

	static {
		loadExistingUsers();
		ResourceLoaderService.loadAllResources();
	}

	public static Optional<UserFactory.AuthenticatedUser> login(String name, String password) {
		if (name == null || password == null) {
			SystemWideLogger.logLoginAttempt(name != null ? name : "<null>", false);
			return Optional.empty();
		}
		UserIndex index = nameIndex.get(name.trim().toLowerCase());
		if (index == null) {
			SystemWideLogger.logLoginAttempt(name.trim(), false);
			return Optional.empty();
		}

		Path credPath = userFolder(index).resolve("credentials.json");
		if (!Files.exists(credPath)) {
			SystemWideLogger.logLoginAttempt(name.trim(), false);
			return Optional.empty();
		}

		try {
			String storedHash = extractValue(Files.readString(credPath), "passwordHash");
			if (storedHash == null || !hashPassword(password).equals(storedHash)) {
				SystemWideLogger.logLoginAttempt(name.trim(), false);
				return Optional.empty();
			}

			String profileJson = Files.readString(userFolder(index).resolve("profile.json"));
			String storedName = extractValue(profileJson, "name");
			User user = new User(index.userId(), storedName, index.role());
			Optional<UserFactory.AuthenticatedUser> result = Optional.ofNullable(UserFactory.reconstitute(user));
			SystemWideLogger.logLoginAttempt(name.trim(), result.isPresent());
			return result;
		} catch (IOException e) {
			SystemWideLogger.logLoginAttempt(name.trim(), false);
			return Optional.empty();
		}
	}

	public static Optional<UserFactory.AuthenticatedUser> register(String name, String password) {
		if (name == null || name.isBlank() || password == null || password.isBlank()) {
			return Optional.empty();
		}
		if (nameIndex.containsKey(name.trim().toLowerCase()))
			return Optional.empty();

		UserFactory.CustomerUser user = UserFactory.createCustomer(name.trim());
		return getAuthenticatedUser(name, password, user);
	}

	public static boolean usernameExists(String name) {
		return name != null && nameIndex.containsKey(name.trim().toLowerCase());
	}

	/**
	 * Creates a user of any role with the given password and adds them to the name
	 * index. Returns empty if the username is already taken. Used by SeedService
	 * only — normal registration goes through register().
	 */
	public static Optional<UserFactory.AuthenticatedUser> seedUser(String name, Role role, String password) {
		if (nameIndex.containsKey(name.trim().toLowerCase()))
			return Optional.empty();

		UserFactory.AuthenticatedUser user = switch (role) {
			case ADMIN -> UserFactory.createAdmin(name.trim());
			case MANAGER -> UserFactory.createManager(name.trim());
			case SUPPORT_STAFF -> UserFactory.createSupport(name.trim());
			case CUSTOMER -> UserFactory.createCustomer(name.trim());
		};
		return getAuthenticatedUser(name, password, user);
	}

	private static Optional<UserFactory.AuthenticatedUser> getAuthenticatedUser(String name, String password,
			UserFactory.AuthenticatedUser user) {
		if (user == null)
			return Optional.empty();

		Path credPath = Paths.get("data", user.data().role().toString(), user.data().id(), "credentials.json");
		try {
			Files.createDirectories(credPath.getParent());
			Files.writeString(credPath, String.format("{\"passwordHash\":\"%s\"}", hashPassword(password)),
					StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
		} catch (IOException e) {
			return Optional.empty();
		}

		nameIndex.put(name.trim().toLowerCase(), new UserIndex(user.data().id(), user.data().role()));
		return Optional.of(user);
	}

	public static String hashPassword(String password) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(password.getBytes());
			StringBuilder sb = new StringBuilder();
			for (byte b : hash)
				sb.append(String.format("%02x", b));
			return sb.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Scans all profile.json files under data/ on startup to rebuild the name index
	 * and sync the ID counter so new users don't conflict with persisted ones.
	 */
	private static void loadExistingUsers() {
		Path dataRoot = Paths.get("data");
		if (!Files.exists(dataRoot))
			return;

		AtomicInteger maxId = new AtomicInteger(0);
		try {
			Files.walk(dataRoot, 3).filter(p -> p.getFileName().toString().equals("profile.json"))
					.forEach(p -> indexProfile(p, maxId));
		} catch (IOException e) {
			SystemWideLogger.logException(e, false);
			return;
		}
		if (maxId.get() > 0)
			UserFactory.setCounter(maxId.get());
	}

	private static void indexProfile(Path profilePath, AtomicInteger maxId) {
		try {
			String content = Files.readString(profilePath);
			String id = extractValue(content, "id");
			String name = extractValue(content, "name");
			String roleStr = extractValue(content, "role");
			if (id == null || name == null || roleStr == null)
				return;

			Role role = Role.valueOf(roleStr);
			nameIndex.put(name.toLowerCase(), new UserIndex(id, role));

			try {
				int idNum = Integer.parseInt(id.split("-")[0]);
				maxId.accumulateAndGet(idNum, Math::max);
			} catch (NumberFormatException ignored) {
			}
		} catch (Exception ignored) {
		}
	}

	private static Path userFolder(UserIndex index) {
		return Paths.get("data", index.role().toString(), index.userId());
	}

	private static String extractValue(String json, String key) {
		return getString(json, key);
	}

	static String getString(String json, String key) {
		String search = "\"" + key + "\":\"";
		int start = json.indexOf(search);
		if (start == -1)
			return null;
		start += search.length();
		int end = json.indexOf("\"", start);
		return end == -1 ? null : json.substring(start, end);
	}
}
