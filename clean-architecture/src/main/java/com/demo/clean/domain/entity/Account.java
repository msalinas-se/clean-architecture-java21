package com.demo.clean.domain.entity;

import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Account — Enterprise Business Rule Entity.
 *
 * <p>Enforces account-level invariants:
 * <ul>
 *   <li>Balance cannot go below zero (no overdraft in this domain)</li>
 *   <li>Daily transfer limit (default $10,000) — resets at midnight UTC</li>
 *   <li>Account currency must match payment currency</li>
 * </ul>
 *
 * <p>The Account is the aggregate root that owns its payments.
 * This is an intentional design choice — the account "knows" how much it has
 * transferred today, so the daily limit check is a pure domain operation.
 */
@Getter
public class Account {

    public static final Money DEFAULT_DAILY_LIMIT = Money.of(10_000.0, Currency.USD);

    private final AccountId accountId;
    private final String ownerId;
    private Money balance;
    private final Money dailyTransferLimit;
    private final List<Payment> payments;
    private final Instant createdAt;

    public static Account create(String ownerId, Money initialBalance, Money dailyTransferLimit) {
        if (ownerId == null || ownerId.isBlank()) throw new DomainException("Owner ID is required");
        if (initialBalance == null) throw new DomainException("Initial balance is required");
        if (dailyTransferLimit == null) throw new DomainException("Daily limit is required");
        if (initialBalance.getCurrency() != dailyTransferLimit.getCurrency()) {
            throw new DomainException("Initial balance and daily limit must share the same currency");
        }
        return new Account(AccountId.generate(), ownerId, initialBalance, dailyTransferLimit, new ArrayList<>(), Instant.now());
    }

    public static Account reconstitute(AccountId id, String ownerId, Money balance,
                                       Money dailyLimit, List<Payment> payments, Instant createdAt) {
        return new Account(id, ownerId, balance, dailyLimit, new ArrayList<>(payments), createdAt);
    }

    private Account(AccountId accountId, String ownerId, Money balance,
                    Money dailyTransferLimit, List<Payment> payments, Instant createdAt) {
        this.accountId = accountId;
        this.ownerId = ownerId;
        this.balance = balance;
        this.dailyTransferLimit = dailyTransferLimit;
        this.payments = payments;
        this.createdAt = createdAt;
    }

    // ─── Business Operations ──────────────────────────────────────────────────

    /**
     * Debits the account balance.
     *
     * @throws DomainException if balance is insufficient or daily limit exceeded
     */
    public void debit(Money amount) {
        requireSameCurrency(amount);
        if (!hasSufficientBalance(amount)) {
            throw new DomainException(
                "INSUFFICIENT_BALANCE",
                "Insufficient balance: available " + balance + ", requested " + amount);
        }
        if (wouldExceedDailyLimit(amount)) {
            Money spent = getDailySpent();
            throw new DomainException(
                "DAILY_LIMIT_EXCEEDED",
                "Daily transfer limit exceeded: limit " + dailyTransferLimit +
                    ", already spent " + spent + ", requested " + amount);
        }
        this.balance = balance.subtract(amount);
    }

    public void credit(Money amount) {
        requireSameCurrency(amount);
        this.balance = balance.add(amount);
    }

    public void addPayment(Payment payment) {
        this.payments.add(payment);
    }

    // ─── Queries ──────────────────────────────────────────────────────────────

    public boolean hasSufficientBalance(Money amount) {
        return balance.isGreaterThanOrEqual(amount);
    }

    public boolean wouldExceedDailyLimit(Money amount) {
        return getDailySpent().add(amount).isGreaterThan(dailyTransferLimit);
    }

    /**
     * Calculates total outbound payments for today (UTC).
     * Pure domain operation — no repository call needed.
     */
    public Money getDailySpent() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return payments.stream()
            .filter(p -> p.isCompleted() || p.isPending())
            .filter(p -> p.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate().equals(today))
            .map(Payment::getAmount)
            .reduce(new Money(java.math.BigDecimal.ZERO, balance.getCurrency()), Money::add);
    }

    public Currency getCurrency() { return balance.getCurrency(); }

    public List<Payment> getPayments() { return Collections.unmodifiableList(payments); }

    // ─── Private ──────────────────────────────────────────────────────────────

    private void requireSameCurrency(Money amount) {
        if (balance.getCurrency() != amount.getCurrency()) {
            throw new DomainException(
                "CURRENCY_MISMATCH",
                "Account currency " + balance.getCurrency() +
                    " does not match payment currency " + amount.getCurrency());
        }
    }
}
