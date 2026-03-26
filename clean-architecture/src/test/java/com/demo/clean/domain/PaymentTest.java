package com.demo.clean.domain;

import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;
import com.demo.clean.domain.valueobject.PaymentId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

/**
 * Exhaustive tests for the Payment entity's enterprise business rules.
 * No Spring context, no mocks — pure domain logic validation.
 */
@DisplayName("Payment Entity")
class PaymentTest {

    private static final AccountId SOURCE = AccountId.of("acct-src");
    private static final AccountId DEST   = AccountId.of("acct-dst");
    private static final Money     AMOUNT = Money.of(500.0, Currency.USD);

    @Nested
    @DisplayName("Creation Rules")
    class CreationRules {

        @Test
        void shouldCreateValidPayment() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);

            assertThat(p.getPaymentId()).isNotNull();
            assertThat(p.getSourceAccountId()).isEqualTo(SOURCE);
            assertThat(p.getDestinationAccountId()).isEqualTo(DEST);
            assertThat(p.getAmount()).isEqualTo(AMOUNT);
            assertThat(p.getStatus()).isEqualTo(Payment.Status.PENDING);
            assertThat(p.isPending()).isTrue();
            assertThat(p.getCreatedAt()).isNotNull();
            assertThat(p.getProcessedAt()).isNull();
            assertThat(p.getFailureReason()).isNull();
        }

        @Test
        void shouldRejectSelfTransfer() {
            assertThatThrownBy(() -> Payment.create(SOURCE, SOURCE, AMOUNT))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("must be different");
        }

        @Test
        void shouldRejectZeroAmount() {
            assertThatThrownBy(() -> Payment.create(SOURCE, DEST, Money.of(0.0, Currency.USD)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("greater than zero");
        }

        @Test
        void shouldRejectNullSource() {
            assertThatThrownBy(() -> Payment.create(null, DEST, AMOUNT))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Source account is required");
        }

        @Test
        void shouldRejectNullDestination() {
            assertThatThrownBy(() -> Payment.create(SOURCE, null, AMOUNT))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Destination account is required");
        }

        @Test
        void shouldRejectNullAmount() {
            assertThatThrownBy(() -> Payment.create(SOURCE, DEST, null))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Payment amount is required");
        }

        @Test
        void eachCreatedPaymentShouldHaveUniqueId() {
            Payment p1 = Payment.create(SOURCE, DEST, AMOUNT);
            Payment p2 = Payment.create(SOURCE, DEST, AMOUNT);
            assertThat(p1.getPaymentId()).isNotEqualTo(p2.getPaymentId());
        }
    }

    @Nested
    @DisplayName("Status Transitions")
    class StatusTransitions {

        @Test
        void pendingPaymentCanBeCompleted() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.complete();

            assertThat(p.isCompleted()).isTrue();
            assertThat(p.getStatus()).isEqualTo(Payment.Status.COMPLETED);
            assertThat(p.getProcessedAt()).isNotNull();
        }

        @Test
        void pendingPaymentCanFail() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.fail("Insufficient balance");

            assertThat(p.isFailed()).isTrue();
            assertThat(p.getFailureReason()).isEqualTo("Insufficient balance");
            assertThat(p.getProcessedAt()).isNotNull();
        }

        @Test
        void pendingPaymentCanBeFlaggedAsFraud() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.flagAsFraud();

            assertThat(p.isFraudSuspected()).isTrue();
            assertThat(p.getFailureReason()).isEqualTo("Fraud detection triggered");
        }

        @Test
        void completedPaymentCannotBeCompletedAgain() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.complete();

            assertThatThrownBy(p::complete)
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("terminal status");
        }

        @Test
        void completedPaymentCannotFail() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.complete();

            assertThatThrownBy(() -> p.fail("late failure"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("terminal status");
        }

        @Test
        void failedPaymentCannotBeFlaggedAsFraud() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.fail("some reason");

            assertThatThrownBy(p::flagAsFraud)
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("terminal status");
        }

        @Test
        void fraudPaymentCannotBeCompleted() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            p.flagAsFraud();

            assertThatThrownBy(p::complete)
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("terminal status");
        }

        @Test
        void failRejectsBlankReason() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            assertThatThrownBy(() -> p.fail(""))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Failure reason cannot be blank");
        }

        @Test
        void failRejectsNullReason() {
            Payment p = Payment.create(SOURCE, DEST, AMOUNT);
            assertThatThrownBy(() -> p.fail(null))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Failure reason cannot be blank");
        }
    }

    @Nested
    @DisplayName("Payment.Status enum")
    class StatusEnum {

        @Test
        void completedIsTerminal() {
            assertThat(Payment.Status.COMPLETED.isTerminal()).isTrue();
        }

        @Test
        void failedIsTerminal() {
            assertThat(Payment.Status.FAILED.isTerminal()).isTrue();
        }

        @Test
        void fraudSuspectedIsTerminal() {
            assertThat(Payment.Status.FRAUD_SUSPECTED.isTerminal()).isTrue();
        }

        @Test
        void pendingIsNotTerminal() {
            assertThat(Payment.Status.PENDING.isTerminal()).isFalse();
        }
    }

    @Nested
    @DisplayName("Reconstitution")
    class Reconstitution {

        @Test
        void shouldReconstituteFromPersistence() {
            PaymentId id = PaymentId.of("pay-123");
            Instant created = Instant.parse("2024-01-15T10:00:00Z");
            Instant processed = Instant.parse("2024-01-15T10:00:01Z");

            Payment p = Payment.reconstitute(id, SOURCE, DEST, AMOUNT,
                Payment.Status.COMPLETED, null, created, processed);

            assertThat(p.getPaymentId()).isEqualTo(id);
            assertThat(p.isCompleted()).isTrue();
            assertThat(p.getCreatedAt()).isEqualTo(created);
            assertThat(p.getProcessedAt()).isEqualTo(processed);
        }
    }
}
