package com.demo.clean.usecase.port.output;

import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.valueobject.AccountId;

import java.util.List;

/**
 * Fraud detection output port.
 *
 * <p>Defined in the Use Cases layer so the Interactor can call it without
 * knowing whether the implementation uses an ML model, a rule engine, or
 * a simple threshold check. The production gateway might call an external
 * fraud-scoring microservice; the test fake uses in-memory counters.
 */
public interface FraudDetectionGateway {

    /**
     * Returns all payments from the given account in the last {@code windowSeconds}.
     * The Interactor decides what to do with this information.
     */
    List<Payment> getRecentPayments(AccountId accountId, int windowSeconds);
}
