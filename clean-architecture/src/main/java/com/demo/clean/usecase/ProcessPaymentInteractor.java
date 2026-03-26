package com.demo.clean.usecase;

import com.demo.clean.domain.entity.Account;
import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.usecase.port.input.PaymentResponse;
import com.demo.clean.usecase.port.input.ProcessPaymentCommand;
import com.demo.clean.usecase.port.output.AccountGateway;
import com.demo.clean.usecase.port.output.FraudDetectionGateway;
import com.demo.clean.usecase.port.output.PaymentGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * ProcessPayment Interactor — Application Business Rules (Use Cases layer).
 *
 * <p>This is the heart of Clean Architecture. The Interactor:
 * <ul>
 *   <li>Orchestrates domain entities and gateways to fulfill the use case</li>
 *   <li>Contains application-specific rules (NOT enterprise-wide entity rules)</li>
 *   <li>Depends only on abstractions defined in this layer (Input/Output Ports)</li>
 *   <li>Has ZERO knowledge of Spring, HTTP, databases, or any framework</li>
 * </ul>
 *
 * <p><b>Application Business Rules encoded here:</b>
 * <ol>
 *   <li>Both accounts must exist</li>
 *   <li>Payment currency must match account currency</li>
 *   <li>Fraud check: ≥3 outbound payments in the last 60s → FRAUD_SUSPECTED</li>
 *   <li>Balance and daily limit checks (delegated to Account entity)</li>
 *   <li>Debit source → Credit destination → Mark COMPLETED (atomic via transaction)</li>
 * </ol>
 *
 * <p><b>Compare with Hexagonal:</b> In Hexagonal Architecture, this class would be
 * called {@code ProcessPaymentService} and would implement the Input Port directly.
 * In Clean Architecture, it implements {@code ProcessPaymentUseCase} (the Input Boundary).
 * Structurally nearly identical — the difference is in naming conventions and the
 * more explicit "Presenter / Output Boundary" pattern that Clean Architecture prescribes.
 */
@RequiredArgsConstructor
@Slf4j
public class ProcessPaymentInteractor implements ProcessPaymentUseCase {

    static final int FRAUD_WINDOW_SECONDS = 60;
    static final int FRAUD_THRESHOLD = 3;

    private final PaymentGateway paymentGateway;
    private final AccountGateway accountGateway;
    private final FraudDetectionGateway fraudGateway;

    @Override
    public PaymentResponse execute(ProcessPaymentCommand command) {
        log.info("[USE_CASE] Processing payment: {} -> {} amount={}",
            command.sourceAccountId(), command.destinationAccountId(), command.money());

        // Step 1 — Load accounts (Application rule: both must exist)
        Account source = accountGateway.findById(command.sourceId())
            .orElseThrow(() -> new DomainException("ACCOUNT_NOT_FOUND",
                "Source account not found: " + command.sourceAccountId()));

        Account destination = accountGateway.findById(command.destinationId())
            .orElseThrow(() -> new DomainException("ACCOUNT_NOT_FOUND",
                "Destination account not found: " + command.destinationAccountId()));

        // Step 2 — Currency check (Application rule: currencies must match)
        if (source.getCurrency() != command.money().getCurrency()) {
            throw new DomainException("CURRENCY_MISMATCH",
                "Account currency " + source.getCurrency() +
                " does not match payment currency " + command.money().getCurrency());
        }

        // Step 3 — Create payment entity (Entity validates self-transfer, zero amount)
        Payment payment = Payment.create(command.sourceId(), command.destinationId(), command.money());

        // Step 4 — Fraud check (Application rule: rate-limit outbound payments)
        List<Payment> recentPayments = fraudGateway.getRecentPayments(
            command.sourceId(), FRAUD_WINDOW_SECONDS);

        if (recentPayments.size() >= FRAUD_THRESHOLD) {
            log.warn("[FRAUD] Flagging payment {} — {} payments in last {}s from account {}",
                payment.getPaymentId(), recentPayments.size(), FRAUD_WINDOW_SECONDS,
                command.sourceAccountId());
            payment.flagAsFraud();
            Payment saved = paymentGateway.save(payment);
            return PaymentResponse.from(saved);
        }

        // Step 5 — Debit source (Entity enforces balance + daily limit)
        try {
            source.debit(command.money());
        } catch (DomainException e) {
            payment.fail(e.getMessage());
            paymentGateway.save(payment);
            throw e;  // Re-throw so the controller can return 422
        }

        // Step 6 — Credit destination
        destination.credit(command.money());

        // Step 7 — Complete payment
        payment.complete();
        source.addPayment(payment);

        // Step 8 — Persist (in production: wrapped in a transaction)
        accountGateway.save(source);
        accountGateway.save(destination);
        Payment saved = paymentGateway.save(payment);

        log.info("[USE_CASE] Payment {} completed successfully", saved.getPaymentId());
        return PaymentResponse.from(saved);
    }
}
