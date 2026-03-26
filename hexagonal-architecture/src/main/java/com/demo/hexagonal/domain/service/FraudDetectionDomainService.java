package com.demo.hexagonal.domain.service;

import com.demo.hexagonal.domain.model.Payment;

import java.util.List;

/**
 * Domain Service — a concept explicit in Hexagonal / DDD but implicit in Clean Architecture.
 *
 * <p>Domain services hold business logic that doesn't naturally belong to a single entity.
 * Fraud detection rules are a classic example: they operate on a collection of Payments
 * from an Account, but don't naturally live on either entity.
 *
 * <p>Compare with Clean Architecture: the same logic lives inside the Interactor.
 * Having an explicit Domain Service here is a DDD influence that Hexagonal embraces more
 * explicitly than Clean Architecture.
 *
 * <p>Crucially: this class has NO infrastructure dependencies — no Spring, no DB, no HTTP.
 * It takes plain domain objects and returns a plain boolean.
 */
public class FraudDetectionDomainService {

    public static final int FRAUD_WINDOW_SECONDS = 60;
    public static final int FRAUD_THRESHOLD = 3;

    /**
     * Returns true if the payment stream indicates fraudulent activity.
     *
     * @param recentPayments payments from the source account in the fraud window
     */
    public boolean isFraudulent(List<Payment> recentPayments) {
        long eligibleCount = recentPayments.stream()
            .filter(p -> !p.isFailed())
            .count();
        return eligibleCount >= FRAUD_THRESHOLD;
    }
}
