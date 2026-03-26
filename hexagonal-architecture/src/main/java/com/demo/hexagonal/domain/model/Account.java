package com.demo.hexagonal.domain.model;

import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Currency;
import com.demo.hexagonal.domain.valueobject.Money;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Account domain model — Hexagonal Architecture version.
 *
 * <p>Same business rules as the Clean Architecture Account entity.
 * Structurally, the primary difference is location:
 * - Clean Architecture: {@code domain/entity/Account.java}
 * - Hexagonal:          {@code domain/model/Account.java}
 *
 * <p>Both are "domain objects" in DDD terms. The naming convention is the
 * most visible architectural difference between the two approaches.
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
        if (initialBalance.getCurrency() != dailyTransferLimit.getCurrency())
            throw new DomainException("Initial balance and daily limit must share the same currency");
        return new Account(AccountId.generate(), ownerId, initialBalance, dailyTransferLimit, new ArrayList<>(), Instant.now());
    }

    public static Account reconstitute(AccountId id, String ownerId, Money balance,
                                        Money dailyLimit, List<Payment> payments, Instant createdAt) {
        return new Account(id, ownerId, balance, dailyLimit, new ArrayList<>(payments), createdAt);
    }

    private Account(AccountId id, String ownerId, Money balance, Money limit, List<Payment> payments, Instant createdAt) {
        this.accountId = id; this.ownerId = ownerId; this.balance = balance;
        this.dailyTransferLimit = limit; this.payments = payments; this.createdAt = createdAt;
    }

    public void debit(Money amount) {
        requireSameCurrency(amount);
        if (!hasSufficientBalance(amount))
            throw new DomainException("INSUFFICIENT_BALANCE", "Insufficient balance: available " + balance + ", requested " + amount);
        if (wouldExceedDailyLimit(amount)) {
            Money spent = getDailySpent();
            throw new DomainException("DAILY_LIMIT_EXCEEDED", "Daily limit exceeded: limit " + dailyTransferLimit + ", spent " + spent + ", requested " + amount);
        }
        this.balance = balance.subtract(amount);
    }

    public void credit(Money amount) {
        requireSameCurrency(amount);
        this.balance = balance.add(amount);
    }

    public void addPayment(Payment payment) { this.payments.add(payment); }

    public boolean hasSufficientBalance(Money amount) { return balance.isGreaterThanOrEqual(amount); }

    public boolean wouldExceedDailyLimit(Money amount) {
        return getDailySpent().add(amount).isGreaterThan(dailyTransferLimit);
    }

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

    private void requireSameCurrency(Money amount) {
        if (balance.getCurrency() != amount.getCurrency())
            throw new DomainException("CURRENCY_MISMATCH", "Account currency " + balance.getCurrency() + " does not match " + amount.getCurrency());
    }
}
