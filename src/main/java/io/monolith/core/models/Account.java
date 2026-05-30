package io.monolith.core.models;

import io.monolith.core.AccessResult;
import io.monolith.core.Capability;
import io.monolith.core.SystemWideLogger;
import io.monolith.core.factories.AccountFactory;
import io.monolith.core.factories.UserFactory;

public class Account implements SecureResource {
	private final String accountId;
	private double balance;
	private final String ownerId;

	public Account(AccountFactory.CreationToken token, String accountId, String ownerId, double initialBalance) {
		if (token == null) {
			throw new SecurityException("Direct Account construction not allowed");
		}
		this.accountId = accountId;
		this.balance = initialBalance;
		this.ownerId = ownerId;
	}

	@Override
	public String getResourceId() {
		return accountId;
	}
	@Override
	public String getOwnerId() {
		return ownerId;
	}

	@Override
	public AccessScope getScope() {
		return AccessScope.PRIVATE;
	}

	@Override
	public String getResourceType() {
		return "Account";
	}

	public double rawBalance() {
		return balance;
	}

	public AccessResult<Double> getBalance(UserFactory.AuthenticatedUser user) {
		var keyOpt = user.getCapability(this, Capability.Read.class);
		if (keyOpt.isEmpty() || !keyOpt.get().getResourceId().equals(this.accountId)) {
			SystemWideLogger.getResource(user, this);
			return AccessResult.deny("Unauthorized read on account " + accountId);
		}
		SystemWideLogger.getResource(user, this);
		return AccessResult.allow(this.balance);
	}

	public AccessResult<Boolean> setBalance(UserFactory.AuthenticatedUser user, double amount) {
		var keyOpt = user.getCapability(this, Capability.Write.class);
		if (keyOpt.isEmpty() || !keyOpt.get().getResourceId().equals(this.accountId)) {
			SystemWideLogger.setResource(user, this, String.valueOf(amount));
			return AccessResult.deny("Unauthorized write on account " + accountId);
		}
		this.balance = amount;
		SystemWideLogger.setResource(user, this, String.valueOf(amount));
		return AccessResult.allow(true);
	}

	public AccessResult<String> getFormattedBalance(UserFactory.AuthenticatedUser user) {
		return getBalance(user).map(b -> String.format("%.2f", b));
	}

	public AccessResult<Double> addBalance(UserFactory.AuthenticatedUser user, double amount) {
		if (amount <= 0) {
			SystemWideLogger.logAccessAttempt(
					user.data().id(), user.data().role().toString(),
					accountId, "WRITE", false, java.util.Optional.of(String.valueOf(amount)));
			return AccessResult.deny("Amount must be positive");
		}
		return getBalance(user).flatMap(current -> setBalance(user, current + amount).map(ignored -> current + amount));
	}
}
