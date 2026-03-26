package com.demo.clean.domain.valueobject;

import com.demo.clean.domain.exception.DomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Money value object — the cornerstone of any financial domain.
 *
 * <p>Rules enforced at construction time (fail-fast):
 * <ul>
 *   <li>Amount cannot be null</li>
 *   <li>Amount cannot be negative (use {@link #isZero()} to detect no-op payments)</li>
 *   <li>Currency cannot be null</li>
 * </ul>
 *
 * <p>Arithmetic operations enforce currency homogeneity — you cannot add USD to EUR.
 * This mirrors how fintech systems at scale handle multi-currency portfolios.
 *
 * <p>Immutable by design: every operation returns a new {@code Money} instance.
 */
public final class Money {

    public static final Money ZERO_USD = new Money(BigDecimal.ZERO, Currency.USD);

    private final BigDecimal amount;
    private final Currency currency;

    public Money(BigDecimal amount, Currency currency) {
        Objects.requireNonNull(amount, "Amount cannot be null");
        Objects.requireNonNull(currency, "Currency cannot be null");
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException("Money amount cannot be negative: " + amount);
        }
        // Always store with 2 decimal places for consistent equality
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        this.currency = currency;
    }

    public static Money of(double amount, Currency currency) {
        return new Money(BigDecimal.valueOf(amount), currency);
    }

    public static Money of(String amount, Currency currency) {
        return new Money(new BigDecimal(amount), currency);
    }

    // ─── Arithmetic ───────────────────────────────────────────────────────────

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.add(other.amount), this.currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        BigDecimal result = this.amount.subtract(other.amount);
        if (result.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException("Subtraction would result in negative money: " + result);
        }
        return new Money(result, this.currency);
    }

    public Money multiply(int factor) {
        return new Money(this.amount.multiply(BigDecimal.valueOf(factor)), this.currency);
    }

    // ─── Comparisons ──────────────────────────────────────────────────────────

    public boolean isGreaterThan(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount) > 0;
    }

    public boolean isGreaterThanOrEqual(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount) >= 0;
    }

    public boolean isLessThan(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount) < 0;
    }

    public boolean isZero() {
        return this.amount.compareTo(BigDecimal.ZERO) == 0;
    }

    // ─── Accessors ────────────────────────────────────────────────────────────

    public BigDecimal getAmount() { return amount; }
    public Currency getCurrency() { return currency; }

    // ─── Equality / toString ──────────────────────────────────────────────────

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money m)) return false;
        return amount.equals(m.amount) && currency == m.currency;
    }

    @Override
    public int hashCode() { return Objects.hash(amount, currency); }

    @Override
    public String toString() { return currency + " " + amount.toPlainString(); }

    // ─── Private ──────────────────────────────────────────────────────────────

    private void requireSameCurrency(Money other) {
        if (this.currency != other.currency) {
            throw new DomainException(
                "Currency mismatch: cannot operate on " + this.currency + " and " + other.currency);
        }
    }
}
