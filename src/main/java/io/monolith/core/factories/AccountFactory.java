package io.monolith.core.factories;

import java.util.concurrent.ConcurrentHashMap;
import io.monolith.core.ResourceRegistry;
import io.monolith.core.models.*;
import io.monolith.services.ServiceManager;

public class AccountFactory {
	private AccountFactory() {
	}

	public static final class CreationToken {
		private CreationToken() {
		}
	}

	private static final CreationToken TOKEN = new CreationToken();
	private static final ConcurrentHashMap<String, Integer> userAccountMatrix = new ConcurrentHashMap<>();

	public static Account createBankAccount(UserFactory.AuthenticatedUser user) {
		String userId = user.data().id();
		int nextIndex = userAccountMatrix.merge(userId, 1, Integer::sum);
		String accountId = String.format("%s_%d", userId, nextIndex);
		Account newAccount = new Account(TOKEN, accountId, userId, 0.0);
		ResourceRegistry.registerResource(newAccount);
		ServiceManager.getInstance().persistResource(user, newAccount);
		return newAccount;
	}

	public static Account reconstitute(String accountId, String ownerId, double balance) {
		Account account = new Account(TOKEN, accountId, ownerId, balance);
		ResourceRegistry.registerReconstituted(account);
		return account;
	}

	public static void syncMatrix(String userId, int index) {
		userAccountMatrix.merge(userId, index, Math::max);
	}
}
