package com.demo.hexagonal.application;

import com.demo.hexagonal.application.port.input.ProcessPaymentUseCase;
import com.demo.hexagonal.application.port.output.AccountRepositoryPort;
import com.demo.hexagonal.application.port.output.PaymentRepositoryPort;
import com.demo.hexagonal.application.service.ProcessPaymentService;
import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.model.Account;
import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.service.FraudDetectionDomainService;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Currency;
import com.demo.hexagonal.domain.valueobject.Money;
import com.demo.hexagonal.domain.valueobject.PaymentId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.*;

/**
 * Application Service tests — Hexagonal Architecture.
 * Same fake-based approach as the Clean Architecture interactor tests.
 * Zero Spring context.
 */
@DisplayName("ProcessPaymentService — Hexagonal")
class ProcessPaymentServiceTest {

    // ─── Fakes ────────────────────────────────────────────────────────────────

    static class FakePaymentRepo implements PaymentRepositoryPort {
        final Map<String, Payment> store = new ConcurrentHashMap<>();
        List<Payment> recentToReturn = new ArrayList<>();

        @Override public Payment save(Payment p) { store.put(p.getPaymentId().value(), p); return p; }
        @Override public Optional<Payment> findById(PaymentId id) { return Optional.ofNullable(store.get(id.value())); }
        @Override public List<Payment> findRecentBySourceAccount(AccountId id, Instant since) { return recentToReturn; }
    }

    static class FakeAccountRepo implements AccountRepositoryPort {
        final Map<String, Account> store = new ConcurrentHashMap<>();
        void seed(Account a) { store.put(a.getAccountId().value(), a); }

        @Override public Optional<Account> findById(AccountId id) { return Optional.ofNullable(store.get(id.value())); }
        @Override public Account save(Account a) { store.put(a.getAccountId().value(), a); return a; }
    }

    // ─── Setup ────────────────────────────────────────────────────────────────

    FakePaymentRepo paymentRepo;
    FakeAccountRepo accountRepo;
    ProcessPaymentService service;
    Account source, destination;

    @BeforeEach
    void setUp() {
        paymentRepo = new FakePaymentRepo();
        accountRepo = new FakeAccountRepo();
        service = new ProcessPaymentService(paymentRepo, accountRepo, new FraudDetectionDomainService());

        source = Account.reconstitute(AccountId.of("src"), "alice",
            Money.of(10_000.0, Currency.USD), Account.DEFAULT_DAILY_LIMIT, new ArrayList<>(), Instant.now());
        destination = Account.reconstitute(AccountId.of("dst"), "bob",
            Money.of(5_000.0, Currency.USD), Account.DEFAULT_DAILY_LIMIT, new ArrayList<>(), Instant.now());

        accountRepo.seed(source);
        accountRepo.seed(destination);
    }

    private ProcessPaymentUseCase.Command cmd(double amount) {
        return new ProcessPaymentUseCase.Command("src", "dst", BigDecimal.valueOf(amount), Currency.USD);
    }

    // ─── Tests ────────────────────────────────────────────────────────────────

    @Test @DisplayName("Happy path")
    void success() {
        var result = service.processPayment(cmd(500.0));
        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(accountRepo.findById(AccountId.of("src")).orElseThrow().getBalance())
            .isEqualTo(Money.of(9_500.0, Currency.USD));
        assertThat(accountRepo.findById(AccountId.of("dst")).orElseThrow().getBalance())
            .isEqualTo(Money.of(5_500.0, Currency.USD));
    }

    @Test @DisplayName("Source not found")
    void sourceNotFound() {
        var cmd = new ProcessPaymentUseCase.Command("missing", "dst", BigDecimal.ONE, Currency.USD);
        assertThatThrownBy(() -> service.processPayment(cmd)).isInstanceOf(DomainException.class).hasMessageContaining("Source account not found");
    }

    @Test @DisplayName("Destination not found")
    void destinationNotFound() {
        var cmd = new ProcessPaymentUseCase.Command("src", "missing", BigDecimal.ONE, Currency.USD);
        assertThatThrownBy(() -> service.processPayment(cmd)).isInstanceOf(DomainException.class).hasMessageContaining("Destination account not found");
    }

    @Test @DisplayName("Currency mismatch")
    void currencyMismatch() {
        var cmd = new ProcessPaymentUseCase.Command("src", "dst", BigDecimal.valueOf(100.0), Currency.EUR);
        assertThatThrownBy(() -> service.processPayment(cmd)).isInstanceOf(DomainException.class).hasMessageContaining("CURRENCY_MISMATCH");
    }

    @Test @DisplayName("Insufficient balance — payment saved as FAILED")
    void insufficientBalance() {
        assertThatThrownBy(() -> service.processPayment(cmd(50_000.0))).isInstanceOf(DomainException.class);
        Payment failed = paymentRepo.store.values().iterator().next();
        assertThat(failed.isFailed()).isTrue();
    }

    @Test @DisplayName("Fraud detected — payment FRAUD_SUSPECTED, no debit")
    void fraud() {
        paymentRepo.recentToReturn = List.of(
            Payment.create(AccountId.of("src"), AccountId.of("other"), Money.of(10.0, Currency.USD)),
            Payment.create(AccountId.of("src"), AccountId.of("other"), Money.of(10.0, Currency.USD)),
            Payment.create(AccountId.of("src"), AccountId.of("other"), Money.of(10.0, Currency.USD))
        );
        var result = service.processPayment(cmd(100.0));
        assertThat(result.status()).isEqualTo("FRAUD_SUSPECTED");
        assertThat(accountRepo.findById(AccountId.of("src")).orElseThrow().getBalance())
            .isEqualTo(Money.of(10_000.0, Currency.USD)); // no debit
    }

    @Test @DisplayName("Two recent payments — below threshold, proceeds")
    void belowFraudThreshold() {
        paymentRepo.recentToReturn = List.of(
            Payment.create(AccountId.of("src"), AccountId.of("other"), Money.of(10.0, Currency.USD)),
            Payment.create(AccountId.of("src"), AccountId.of("other"), Money.of(10.0, Currency.USD))
        );
        assertThat(service.processPayment(cmd(100.0)).status()).isEqualTo("COMPLETED");
    }
}
