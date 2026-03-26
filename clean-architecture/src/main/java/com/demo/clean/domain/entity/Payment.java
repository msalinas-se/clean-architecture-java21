package com.demo.clean.domain.entity;

import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Money;
import com.demo.clean.domain.valueobject.PaymentId;
import lombok.Getter;

import java.time.Instant;

/**
 * Payment — Enterprise Business Rule Entity (Uncle Bob's innermost circle).
 *
 * <p>This entity encapsulates ALL rules that apply to a payment regardless of
 * the application using it. These rules would be true in a batch processor,
 * a REST API, or a CLI tool — they are not tied to any use case.
 *
 * <p>Rules enforced by this entity:
 * <ul>
 *   <li>Amount must be positive (> 0)</li>
 *   <li>Source and destination accounts must be different</li>
 *   <li>Status transitions are valid (PENDING → COMPLETED | FAILED | FRAUD_SUSPECTED)</li>
 *   <li>A completed or failed payment cannot be re-processed</li>
 * </ul>
 */
@Getter
public class Payment {

    public enum Status {
        PENDING,
        COMPLETED,
        FAILED,
        FRAUD_SUSPECTED;

        public boolean isTerminal() {
            return this == COMPLETED || this == FAILED || this == FRAUD_SUSPECTED;
        }
    }

    private final PaymentId paymentId;
    private final AccountId sourceAccountId;
    private final AccountId destinationAccountId;
    private final Money amount;
    private Status status;
    private String failureReason;
    private final Instant createdAt;
    private Instant processedAt;

    /**
     * Factory method — validates all enterprise rules before creating the entity.
     * Keeps the constructor private to enforce invariants.
     */
    public static Payment create(AccountId sourceAccountId,
                                 AccountId destinationAccountId,
                                 Money amount) {
        validateCreation(sourceAccountId, destinationAccountId, amount);
        return new Payment(
            PaymentId.generate(),
            sourceAccountId,
            destinationAccountId,
            amount,
            Status.PENDING,
            Instant.now()
        );
    }

    /** Reconstitution from persistence — skips creation validation. */
    public static Payment reconstitute(PaymentId paymentId,
                                       AccountId sourceAccountId,
                                       AccountId destinationAccountId,
                                       Money amount,
                                       Status status,
                                       String failureReason,
                                       Instant createdAt,
                                       Instant processedAt) {
        Payment p = new Payment(paymentId, sourceAccountId, destinationAccountId, amount, status, createdAt);
        p.failureReason = failureReason;
        p.processedAt = processedAt;
        return p;
    }

    private Payment(PaymentId paymentId, AccountId sourceAccountId, AccountId destinationAccountId,
                    Money amount, Status status, Instant createdAt) {
        this.paymentId = paymentId;
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    // ─── Status Transitions ───────────────────────────────────────────────────

    public void complete() {
        requireNonTerminal();
        this.status = Status.COMPLETED;
        this.processedAt = Instant.now();
    }

    public void fail(String reason) {
        requireNonTerminal();
        if (reason == null || reason.isBlank()) {
            throw new DomainException("Failure reason cannot be blank");
        }
        this.status = Status.FAILED;
        this.failureReason = reason;
        this.processedAt = Instant.now();
    }

    public void flagAsFraud() {
        requireNonTerminal();
        this.status = Status.FRAUD_SUSPECTED;
        this.failureReason = "Fraud detection triggered";
        this.processedAt = Instant.now();
    }

    // ─── Queries ──────────────────────────────────────────────────────────────

    public boolean isPending()        { return status == Status.PENDING; }
    public boolean isCompleted()      { return status == Status.COMPLETED; }
    public boolean isFailed()         { return status == Status.FAILED; }
    public boolean isFraudSuspected() { return status == Status.FRAUD_SUSPECTED; }

    // ─── Private ──────────────────────────────────────────────────────────────

    private static void validateCreation(AccountId src, AccountId dst, Money amount) {
        if (src == null) throw new DomainException("Source account is required");
        if (dst == null) throw new DomainException("Destination account is required");
        if (amount == null) throw new DomainException("Payment amount is required");

        if (src.equals(dst)) {
            throw new DomainException("SELF_TRANSFER", "Source and destination accounts must be different");
        }
        if (amount.isZero()) {
            throw new DomainException("ZERO_AMOUNT", "Payment amount must be greater than zero");
        }
    }

    private void requireNonTerminal() {
        if (status.isTerminal()) {
            throw new DomainException(
                "INVALID_TRANSITION",
                "Cannot transition payment " + paymentId + " from terminal status: " + status);
        }
    }
}
