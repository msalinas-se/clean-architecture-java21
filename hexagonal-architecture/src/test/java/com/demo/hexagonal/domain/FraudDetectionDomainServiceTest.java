package com.demo.hexagonal.domain;

import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.service.FraudDetectionDomainService;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Currency;
import com.demo.hexagonal.domain.valueobject.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Tests for the FraudDetectionDomainService.
 *
 * <p>This test class exists in the hexagonal module but not in the clean-architecture
 * module because Hexagonal explicitly extracts fraud logic into a Domain Service,
 * while Clean Architecture inlines it in the Interactor.
 *
 * <p>Having an explicit Domain Service makes this logic independently testable —
 * another advantage of the Hexagonal + DDD approach.
 */
@DisplayName("FraudDetectionDomainService")
class FraudDetectionDomainServiceTest {

    FraudDetectionDomainService service;

    private static final AccountId SRC = AccountId.of("acct-src");
    private static final AccountId DST = AccountId.of("acct-dst");
    private static final Money AMOUNT  = Money.of(100.0, Currency.USD);

    @BeforeEach
    void setUp() { service = new FraudDetectionDomainService(); }

    @Test
    @DisplayName("Empty payment history is not fraudulent")
    void emptyIsNotFraud() {
        assertThat(service.isFraudulent(List.of())).isFalse();
    }

    @Test
    @DisplayName("Below threshold (2 payments) is not fraudulent")
    void belowThreshold() {
        List<Payment> payments = List.of(
            Payment.create(SRC, DST, AMOUNT),
            Payment.create(SRC, DST, AMOUNT)
        );
        assertThat(service.isFraudulent(payments)).isFalse();
    }

    @Test
    @DisplayName("At threshold (3 payments) is fraudulent")
    void atThreshold() {
        List<Payment> payments = List.of(
            Payment.create(SRC, DST, AMOUNT),
            Payment.create(SRC, DST, AMOUNT),
            Payment.create(SRC, DST, AMOUNT)
        );
        assertThat(service.isFraudulent(payments)).isTrue();
    }

    @Test
    @DisplayName("Above threshold is fraudulent")
    void aboveThreshold() {
        List<Payment> payments = List.of(
            Payment.create(SRC, DST, AMOUNT),
            Payment.create(SRC, DST, AMOUNT),
            Payment.create(SRC, DST, AMOUNT),
            Payment.create(SRC, DST, AMOUNT)
        );
        assertThat(service.isFraudulent(payments)).isTrue();
    }

    @Test
    @DisplayName("Failed payments do not count toward fraud threshold")
    void failedPaymentsExcluded() {
        Payment p1 = Payment.create(SRC, DST, AMOUNT); p1.fail("declined");
        Payment p2 = Payment.create(SRC, DST, AMOUNT); p2.fail("declined");
        Payment p3 = Payment.create(SRC, DST, AMOUNT); p3.fail("declined");

        // 3 failed payments should NOT trigger fraud
        assertThat(service.isFraudulent(List.of(p1, p2, p3))).isFalse();
    }

    @Test
    @DisplayName("Mix of failed and pending: only non-failed count")
    void mixedStatusCounting() {
        Payment failed = Payment.create(SRC, DST, AMOUNT); failed.fail("x");
        Payment pending1 = Payment.create(SRC, DST, AMOUNT);
        Payment pending2 = Payment.create(SRC, DST, AMOUNT);

        // 1 failed + 2 pending = 2 eligible → below threshold
        assertThat(service.isFraudulent(List.of(failed, pending1, pending2))).isFalse();

        Payment pending3 = Payment.create(SRC, DST, AMOUNT);
        // 1 failed + 3 pending = 3 eligible → at threshold
        assertThat(service.isFraudulent(List.of(failed, pending1, pending2, pending3))).isTrue();
    }
}
