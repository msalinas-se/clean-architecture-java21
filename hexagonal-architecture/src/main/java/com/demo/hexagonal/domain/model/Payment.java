package com.demo.hexagonal.domain.model;

import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Money;
import com.demo.hexagonal.domain.valueobject.PaymentId;
import lombok.Getter;

import java.time.Instant;

/**
 * Payment domain model — same enterprise rules as the Clean Architecture version.
 *
 * <p>In Hexagonal Architecture, the domain model lives at the center of the hexagon.
 * No ports, no adapters, no Spring — just pure business logic.
 *
 * <p>Structural difference from Clean Architecture: Hexagonal Architecture calls this
 * a "Domain Model" (DDD term), while Clean Architecture calls it an "Entity" (Uncle Bob term).
 * Functionally identical — the naming is the main distinction.
 */
@Getter
public class Payment {

    public enum Status {
        PENDING, COMPLETED, FAILED, FRAUD_SUSPECTED;
        public boolean isTerminal() { return this == COMPLETED || this == FAILED || this == FRAUD_SUSPECTED; }
    }

    private final PaymentId paymentId;
    private final AccountId sourceAccountId;
    private final AccountId destinationAccountId;
    private final Money amount;
    private Status status;
    private String failureReason;
    private final Instant createdAt;
    private Instant processedAt;

    public static Payment create(AccountId src, AccountId dst, Money amount) {
        if (src == null) throw new DomainException("Source account is required");
        if (dst == null) throw new DomainException("Destination account is required");
        if (amount == null) throw new DomainException("Payment amount is required");
        if (src.equals(dst)) throw new DomainException("SELF_TRANSFER", "Source and destination accounts must be different");
        if (amount.isZero()) throw new DomainException("ZERO_AMOUNT", "Payment amount must be greater than zero");
        return new Payment(PaymentId.generate(), src, dst, amount, Status.PENDING, Instant.now());
    }

    public static Payment reconstitute(PaymentId id, AccountId src, AccountId dst, Money amount,
                                        Status status, String failureReason, Instant createdAt, Instant processedAt) {
        Payment p = new Payment(id, src, dst, amount, status, createdAt);
        p.failureReason = failureReason;
        p.processedAt = processedAt;
        return p;
    }

    private Payment(PaymentId id, AccountId src, AccountId dst, Money amount, Status status, Instant createdAt) {
        this.paymentId = id; this.sourceAccountId = src; this.destinationAccountId = dst;
        this.amount = amount; this.status = status; this.createdAt = createdAt;
    }

    public void complete() { requireNonTerminal(); status = Status.COMPLETED; processedAt = Instant.now(); }

    public void fail(String reason) {
        requireNonTerminal();
        if (reason == null || reason.isBlank()) throw new DomainException("Failure reason cannot be blank");
        status = Status.FAILED; failureReason = reason; processedAt = Instant.now();
    }

    public void flagAsFraud() { requireNonTerminal(); status = Status.FRAUD_SUSPECTED; failureReason = "Fraud detection triggered"; processedAt = Instant.now(); }

    public boolean isPending()        { return status == Status.PENDING; }
    public boolean isCompleted()      { return status == Status.COMPLETED; }
    public boolean isFailed()         { return status == Status.FAILED; }
    public boolean isFraudSuspected() { return status == Status.FRAUD_SUSPECTED; }

    private void requireNonTerminal() {
        if (status.isTerminal())
            throw new DomainException("INVALID_TRANSITION", "Cannot transition from terminal status: " + status);
    }
}
