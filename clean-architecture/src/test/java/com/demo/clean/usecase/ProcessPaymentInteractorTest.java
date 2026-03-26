package com.demo.clean.usecase;

import com.demo.clean.domain.entity.Account;
import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;
import com.demo.clean.usecase.port.input.PaymentResponse;
import com.demo.clean.usecase.port.input.ProcessPaymentCommand;
import com.demo.clean.usecase.port.output.AccountGateway;
import com.demo.clean.usecase.port.output.FraudDetectionGateway;
import com.demo.clean.usecase.port.output.PaymentGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.*;

/**
 * Use case tests using in-memory fakes — NOT Mockito.
 *
 * <p>We intentionally avoid mocks here to show the use case behavior under
 * realistic conditions. In-memory fakes are more honest than mocks because
 * they enforce the contract (e.g. you can't save what doesn't exist).
 *
 * <p>The test fixture wires the full use case: Interactor + Fakes.
 * Zero Spring context — this runs in milliseconds.
 */
@DisplayName("ProcessPaymentInteractor — Use Case Tests")
class ProcessPaymentInteractorTest {

    // ─── Test Fakes ───────────────────────────────────────────────────────────

    static class FakePaymentGateway implements PaymentGateway, FraudDetectionGateway {
        final Map<String, Payment> store = new ConcurrentHashMap<>();
        List<Payment> recentPaymentsToReturn = new ArrayList<>();

        @Override
        public Payment save(Payment p) { store.put(p.getPaymentId().value(), p); return p; }

        @Override
        public Optional<Payment> findById(com.demo.clean.domain.valueobject.PaymentId id) {
            return Optional.ofNullable(store.get(id.value()));
        }

        @Override
        public List<Payment> getRecentPayments(AccountId accountId, int windowSeconds) {
            return recentPaymentsToReturn;
        }
    }

    static class FakeAccountGateway implements AccountGateway {
        final Map<String, Account> store = new ConcurrentHashMap<>();

        void seed(Account account) { store.put(account.getAccountId().value(), account); }

        @Override
        public Optional<Account> findById(AccountId id) {
            return Optional.ofNullable(store.get(id.value()));
        }

        @Override
        public Account save(Account account) {
            store.put(account.getAccountId().value(), account);
            return account;
        }
    }

    // ─── Setup ────────────────────────────────────────────────────────────────

    FakePaymentGateway paymentGateway;
    FakeAccountGateway accountGateway;
    ProcessPaymentInteractor interactor;

    Account source;
    Account destination;

    @BeforeEach
    void setUp() {
        paymentGateway = new FakePaymentGateway();
        accountGateway = new FakeAccountGateway();
        interactor = new ProcessPaymentInteractor(paymentGateway, accountGateway, paymentGateway);

        source = Account.reconstitute(
            AccountId.of("acct-src"), "alice",
            Money.of(10_000.0, Currency.USD),
            Account.DEFAULT_DAILY_LIMIT,
            new ArrayList<>(), java.time.Instant.now());

        destination = Account.reconstitute(
            AccountId.of("acct-dst"), "bob",
            Money.of(5_000.0, Currency.USD),
            Account.DEFAULT_DAILY_LIMIT,
            new ArrayList<>(), java.time.Instant.now());

        accountGateway.seed(source);
        accountGateway.seed(destination);
    }

    private ProcessPaymentCommand command(double amount) {
        return new ProcessPaymentCommand("acct-src", "acct-dst", BigDecimal.valueOf(amount), Currency.USD);
    }

    // ─── Happy Path ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("Happy path: payment is completed and balances updated")
    void successfulPayment() {
        PaymentResponse response = interactor.execute(command(1_000.0));

        assertThat(response.status()).isEqualTo("COMPLETED");
        assertThat(response.amount()).isEqualByComparingTo("1000.00");
        assertThat(response.processedAt()).isNotNull();

        // Verify source was debited
        Account updatedSource = accountGateway.findById(AccountId.of("acct-src")).orElseThrow();
        assertThat(updatedSource.getBalance()).isEqualTo(Money.of(9_000.0, Currency.USD));

        // Verify destination was credited
        Account updatedDest = accountGateway.findById(AccountId.of("acct-dst")).orElseThrow();
        assertThat(updatedDest.getBalance()).isEqualTo(Money.of(6_000.0, Currency.USD));

        // Verify payment was persisted
        assertThat(paymentGateway.store).hasSize(1);
    }

    // ─── Account Not Found ────────────────────────────────────────────────────

    @Test
    @DisplayName("Source account not found → ACCOUNT_NOT_FOUND")
    void sourceAccountNotFound() {
        ProcessPaymentCommand cmd = new ProcessPaymentCommand(
            "acct-missing", "acct-dst", BigDecimal.valueOf(100.0), Currency.USD);

        assertThatThrownBy(() -> interactor.execute(cmd))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("Source account not found");
    }

    @Test
    @DisplayName("Destination account not found → ACCOUNT_NOT_FOUND")
    void destinationAccountNotFound() {
        ProcessPaymentCommand cmd = new ProcessPaymentCommand(
            "acct-src", "acct-missing", BigDecimal.valueOf(100.0), Currency.USD);

        assertThatThrownBy(() -> interactor.execute(cmd))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("Destination account not found");
    }

    // ─── Currency Mismatch ────────────────────────────────────────────────────

    @Test
    @DisplayName("Payment currency doesn't match account currency → CURRENCY_MISMATCH")
    void currencyMismatch() {
        ProcessPaymentCommand cmd = new ProcessPaymentCommand(
            "acct-src", "acct-dst", BigDecimal.valueOf(100.0), Currency.EUR);

        assertThatThrownBy(() -> interactor.execute(cmd))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("CURRENCY_MISMATCH");
    }

    // ─── Insufficient Balance ─────────────────────────────────────────────────

    @Test
    @DisplayName("Insufficient balance → payment FAILED, re-throws exception")
    void insufficientBalance() {
        ProcessPaymentCommand cmd = command(50_000.0); // More than the 10,000 balance

        assertThatThrownBy(() -> interactor.execute(cmd))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("INSUFFICIENT_BALANCE");

        // Payment should be persisted as FAILED
        Payment failedPayment = paymentGateway.store.values().iterator().next();
        assertThat(failedPayment.isFailed()).isTrue();
        assertThat(failedPayment.getFailureReason()).contains("Insufficient balance");
    }

    // ─── Fraud Detection ──────────────────────────────────────────────────────

    @Test
    @DisplayName("3 recent payments → payment FRAUD_SUSPECTED, no debit")
    void fraudDetected() {
        // Simulate 3 recent payments already in the window
        paymentGateway.recentPaymentsToReturn = List.of(
            Payment.create(AccountId.of("acct-src"), AccountId.of("other"), Money.of(10.0, Currency.USD)),
            Payment.create(AccountId.of("acct-src"), AccountId.of("other"), Money.of(10.0, Currency.USD)),
            Payment.create(AccountId.of("acct-src"), AccountId.of("other"), Money.of(10.0, Currency.USD))
        );

        PaymentResponse response = interactor.execute(command(100.0));

        assertThat(response.status()).isEqualTo("FRAUD_SUSPECTED");

        // Source balance should NOT have changed — no debit occurred
        Account src = accountGateway.findById(AccountId.of("acct-src")).orElseThrow();
        assertThat(src.getBalance()).isEqualTo(Money.of(10_000.0, Currency.USD));
    }

    @Test
    @DisplayName("2 recent payments is below threshold — payment proceeds normally")
    void twoRecentPaymentsBelowThreshold() {
        paymentGateway.recentPaymentsToReturn = List.of(
            Payment.create(AccountId.of("acct-src"), AccountId.of("other"), Money.of(10.0, Currency.USD)),
            Payment.create(AccountId.of("acct-src"), AccountId.of("other"), Money.of(10.0, Currency.USD))
        );

        PaymentResponse response = interactor.execute(command(100.0));
        assertThat(response.status()).isEqualTo("COMPLETED");
    }

    // ─── Command Validation ───────────────────────────────────────────────────

    @Nested
    @DisplayName("Command validation")
    class CommandValidation {

        @Test
        void rejectsBlankSourceId() {
            assertThatThrownBy(() ->
                new ProcessPaymentCommand("", "acct-dst", BigDecimal.ONE, Currency.USD))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void rejectsBlankDestinationId() {
            assertThatThrownBy(() ->
                new ProcessPaymentCommand("acct-src", "", BigDecimal.ONE, Currency.USD))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void rejectsZeroAmount() {
            assertThatThrownBy(() ->
                new ProcessPaymentCommand("acct-src", "acct-dst", BigDecimal.ZERO, Currency.USD))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("amount must be positive");
        }

        @Test
        void rejectsNegativeAmount() {
            assertThatThrownBy(() ->
                new ProcessPaymentCommand("acct-src", "acct-dst", BigDecimal.valueOf(-1), Currency.USD))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void rejectsNullCurrency() {
            assertThatThrownBy(() ->
                new ProcessPaymentCommand("acct-src", "acct-dst", BigDecimal.ONE, null))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void commandExposesConvenienceMethods() {
            ProcessPaymentCommand cmd = new ProcessPaymentCommand(
                "acct-src", "acct-dst", BigDecimal.valueOf(100.0), Currency.USD);

            assertThat(cmd.sourceId()).isEqualTo(AccountId.of("acct-src"));
            assertThat(cmd.destinationId()).isEqualTo(AccountId.of("acct-dst"));
            assertThat(cmd.money()).isEqualTo(Money.of(100.0, Currency.USD));
        }
    }
}
