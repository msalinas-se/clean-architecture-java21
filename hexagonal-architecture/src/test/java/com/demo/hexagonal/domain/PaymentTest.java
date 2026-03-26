package com.demo.hexagonal.domain;

import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Currency;
import com.demo.hexagonal.domain.valueobject.Money;
import com.demo.hexagonal.domain.valueobject.PaymentId;
import org.junit.jupiter.api.*;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

@DisplayName("Payment — Hexagonal")
class PaymentTest {

    private static final AccountId SRC    = AccountId.of("src");
    private static final AccountId DST    = AccountId.of("dst");
    private static final Money     AMOUNT = Money.of(200.0, Currency.USD);

    @Nested @DisplayName("Creation") class Creation {
        @Test void valid() {
            Payment p = Payment.create(SRC, DST, AMOUNT);
            assertThat(p.isPending()).isTrue();
            assertThat(p.getPaymentId()).isNotNull();
            assertThat(p.getProcessedAt()).isNull();
        }
        @Test void selfTransfer() { assertThatThrownBy(() -> Payment.create(SRC, SRC, AMOUNT)).isInstanceOf(DomainException.class).hasMessageContaining("must be different"); }
        @Test void zeroAmount() { assertThatThrownBy(() -> Payment.create(SRC, DST, Money.of(0.0, Currency.USD))).isInstanceOf(DomainException.class).hasMessageContaining("greater than zero"); }
        @Test void nullSrc() { assertThatThrownBy(() -> Payment.create(null, DST, AMOUNT)).isInstanceOf(DomainException.class); }
        @Test void nullDst() { assertThatThrownBy(() -> Payment.create(SRC, null, AMOUNT)).isInstanceOf(DomainException.class); }
        @Test void nullAmount() { assertThatThrownBy(() -> Payment.create(SRC, DST, null)).isInstanceOf(DomainException.class); }
        @Test void uniqueIds() { assertThat(Payment.create(SRC, DST, AMOUNT).getPaymentId()).isNotEqualTo(Payment.create(SRC, DST, AMOUNT).getPaymentId()); }
    }

    @Nested @DisplayName("Status Transitions") class Transitions {
        @Test void completes() { Payment p = Payment.create(SRC, DST, AMOUNT); p.complete(); assertThat(p.isCompleted()).isTrue(); assertThat(p.getProcessedAt()).isNotNull(); }
        @Test void fails() { Payment p = Payment.create(SRC, DST, AMOUNT); p.fail("reason"); assertThat(p.isFailed()).isTrue(); assertThat(p.getFailureReason()).isEqualTo("reason"); }
        @Test void fraud() { Payment p = Payment.create(SRC, DST, AMOUNT); p.flagAsFraud(); assertThat(p.isFraudSuspected()).isTrue(); }
        @Test void cannotCompleteCompleted() { Payment p = Payment.create(SRC, DST, AMOUNT); p.complete(); assertThatThrownBy(p::complete).isInstanceOf(DomainException.class).hasMessageContaining("terminal"); }
        @Test void cannotFailCompleted() { Payment p = Payment.create(SRC, DST, AMOUNT); p.complete(); assertThatThrownBy(() -> p.fail("late")).isInstanceOf(DomainException.class); }
        @Test void cannotFraudFailed() { Payment p = Payment.create(SRC, DST, AMOUNT); p.fail("r"); assertThatThrownBy(p::flagAsFraud).isInstanceOf(DomainException.class); }
        @Test void cannotCompleteFromFraud() { Payment p = Payment.create(SRC, DST, AMOUNT); p.flagAsFraud(); assertThatThrownBy(p::complete).isInstanceOf(DomainException.class); }
        @Test void failBlankReason() { assertThatThrownBy(() -> Payment.create(SRC, DST, AMOUNT).fail("")).isInstanceOf(DomainException.class); }
        @Test void failNullReason() { assertThatThrownBy(() -> Payment.create(SRC, DST, AMOUNT).fail(null)).isInstanceOf(DomainException.class); }
    }

    @Nested @DisplayName("Status enum") class StatusEnum {
        @Test void completed() { assertThat(Payment.Status.COMPLETED.isTerminal()).isTrue(); }
        @Test void failed() { assertThat(Payment.Status.FAILED.isTerminal()).isTrue(); }
        @Test void fraudSuspected() { assertThat(Payment.Status.FRAUD_SUSPECTED.isTerminal()).isTrue(); }
        @Test void pending() { assertThat(Payment.Status.PENDING.isTerminal()).isFalse(); }
    }

    @Nested @DisplayName("Reconstitution") class Reconstitution {
        @Test void fromPersistence() {
            PaymentId id = PaymentId.of("pay-hex-1");
            Payment p = Payment.reconstitute(id, SRC, DST, AMOUNT, Payment.Status.COMPLETED, null,
                Instant.parse("2024-01-01T00:00:00Z"), Instant.parse("2024-01-01T00:00:01Z"));
            assertThat(p.isCompleted()).isTrue();
            assertThat(p.getPaymentId()).isEqualTo(id);
        }
    }
}
