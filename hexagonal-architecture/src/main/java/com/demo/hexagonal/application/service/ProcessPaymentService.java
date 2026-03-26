package com.demo.hexagonal.application.service;

import com.demo.hexagonal.application.port.input.ProcessPaymentUseCase;
import com.demo.hexagonal.application.port.output.AccountRepositoryPort;
import com.demo.hexagonal.application.port.output.PaymentRepositoryPort;
import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.model.Account;
import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.service.FraudDetectionDomainService;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Money;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.List;

/**
 * Application Service — Hexagonal Architecture.
 *
 * <p>This class IS the implementation of the Input Port ({@link ProcessPaymentUseCase}).
 * It implements the interface, making it directly usable by primary adapters.
 *
 * <p><b>Key structural difference from Clean Architecture:</b>
 * <pre>
 * Clean Architecture:
 *   Controller → ProcessPaymentUseCase (interface)
 *                      ↑ implemented by
 *               ProcessPaymentInteractor (class)
 *
 * Hexagonal Architecture:
 *   Primary Adapter → ProcessPaymentUseCase (interface)
 *                           ↑ implemented by
 *                   ProcessPaymentService (class)  ← you are here
 * </pre>
 *
 * <p>The pattern is structurally the same. The difference:
 * <ol>
 *   <li>Naming: "Service" vs "Interactor" — cosmetic</li>
 *   <li>Fraud detection: extracted to a Domain Service in Hexagonal vs inline in Interactor</li>
 *   <li>No explicit "Output Boundary" in Hexagonal — service returns data directly</li>
 * </ol>
 */
@RequiredArgsConstructor
@Slf4j
public class ProcessPaymentService implements ProcessPaymentUseCase {

    private final PaymentRepositoryPort paymentRepository;
    private final AccountRepositoryPort accountRepository;
    private final FraudDetectionDomainService fraudService;

    @Override
    public PaymentResult processPayment(Command command) {
        log.info("[HEX_SERVICE] Processing payment {} -> {} amount={}",
            command.sourceAccountId(), command.destinationAccountId(), command.amount());

        // Load accounts
        Account source = accountRepository.findById(AccountId.of(command.sourceAccountId()))
            .orElseThrow(() -> new DomainException("ACCOUNT_NOT_FOUND",
                "Source account not found: " + command.sourceAccountId()));

        Account destination = accountRepository.findById(AccountId.of(command.destinationAccountId()))
            .orElseThrow(() -> new DomainException("ACCOUNT_NOT_FOUND",
                "Destination account not found: " + command.destinationAccountId()));

        Money amount = new Money(command.amount(), command.currency());

        // Currency check
        if (source.getCurrency() != amount.getCurrency())
            throw new DomainException("CURRENCY_MISMATCH",
                "Account currency " + source.getCurrency() + " does not match payment currency " + amount.getCurrency());

        // Create payment domain object
        Payment payment = Payment.create(
            AccountId.of(command.sourceAccountId()),
            AccountId.of(command.destinationAccountId()),
            amount);

        // Fraud check — delegated to Domain Service (Hexagonal DDD influence)
        Instant fraudWindowStart = Instant.now().minusSeconds(FraudDetectionDomainService.FRAUD_WINDOW_SECONDS);
        List<Payment> recentPayments = paymentRepository.findRecentBySourceAccount(
            AccountId.of(command.sourceAccountId()), fraudWindowStart);

        if (fraudService.isFraudulent(recentPayments)) {
            log.warn("[FRAUD] Flagging payment {} — {} payments in window from {}",
                payment.getPaymentId(), recentPayments.size(), command.sourceAccountId());
            payment.flagAsFraud();
            return toResult(paymentRepository.save(payment));
        }

        // Debit source
        try {
            source.debit(amount);
        } catch (DomainException e) {
            payment.fail(e.getMessage());
            paymentRepository.save(payment);
            throw e;
        }

        // Credit destination
        destination.credit(amount);
        payment.complete();
        source.addPayment(payment);

        accountRepository.save(source);
        accountRepository.save(destination);
        Payment saved = paymentRepository.save(payment);

        log.info("[HEX_SERVICE] Payment {} completed", saved.getPaymentId());
        return toResult(saved);
    }

    private PaymentResult toResult(Payment p) {
        return new PaymentResult(
            p.getPaymentId().value(),
            p.getStatus().name(),
            p.getFailureReason(),
            p.getAmount().getAmount(),
            p.getAmount().getCurrency().name()
        );
    }
}
