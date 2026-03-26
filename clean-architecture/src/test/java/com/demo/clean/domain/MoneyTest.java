package com.demo.clean.domain;

import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;

/**
 * Pure unit tests for the Money value object.
 * Zero dependencies — no Spring, no mocks, no database.
 * This is exactly what 100% domain coverage looks like.
 */
@DisplayName("Money Value Object")
class MoneyTest {

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        void shouldCreateValidMoney() {
            Money money = Money.of(100.0, Currency.USD);
            assertThat(money.getAmount()).isEqualByComparingTo("100.00");
            assertThat(money.getCurrency()).isEqualTo(Currency.USD);
        }

        @Test
        void shouldAllowZeroAmount() {
            Money money = Money.of(0.0, Currency.USD);
            assertThat(money.isZero()).isTrue();
        }

        @Test
        void shouldNormalizeScaleTo2DecimalPlaces() {
            Money money = new Money(new BigDecimal("100.999"), Currency.USD);
            // 100.999 rounds to 101.00 with HALF_UP
            assertThat(money.getAmount()).isEqualByComparingTo("101.00");
        }

        @Test
        void shouldRejectNegativeAmount() {
            assertThatThrownBy(() -> Money.of(-0.01, Currency.USD))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("cannot be negative");
        }

        @Test
        void shouldRejectNullAmount() {
            assertThatThrownBy(() -> new Money(null, Currency.USD))
                .isInstanceOf(NullPointerException.class);
        }

        @Test
        void shouldRejectNullCurrency() {
            assertThatThrownBy(() -> new Money(BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class);
        }

        @Test
        void shouldCreateFromStringAmount() {
            Money money = Money.of("1234.56", Currency.EUR);
            assertThat(money.getAmount()).isEqualByComparingTo("1234.56");
        }
    }

    @Nested
    @DisplayName("Arithmetic")
    class Arithmetic {

        @Test
        void shouldAddSameCurrency() {
            Money a = Money.of(100.0, Currency.USD);
            Money b = Money.of(50.0, Currency.USD);
            assertThat(a.add(b)).isEqualTo(Money.of(150.0, Currency.USD));
        }

        @Test
        void shouldSubtractSameCurrency() {
            Money a = Money.of(100.0, Currency.USD);
            Money b = Money.of(30.0, Currency.USD);
            assertThat(a.subtract(b)).isEqualTo(Money.of(70.0, Currency.USD));
        }

        @Test
        void shouldRejectSubtractionResultingInNegative() {
            Money a = Money.of(10.0, Currency.USD);
            Money b = Money.of(20.0, Currency.USD);
            assertThatThrownBy(() -> a.subtract(b))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("negative");
        }

        @Test
        void shouldMultiplyByFactor() {
            Money money = Money.of(25.0, Currency.USD);
            assertThat(money.multiply(4)).isEqualTo(Money.of(100.0, Currency.USD));
        }

        @Test
        void shouldRejectAddWithDifferentCurrency() {
            Money usd = Money.of(100.0, Currency.USD);
            Money eur = Money.of(100.0, Currency.EUR);
            assertThatThrownBy(() -> usd.add(eur))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Currency mismatch");
        }

        @Test
        void shouldRejectSubtractWithDifferentCurrency() {
            Money usd = Money.of(100.0, Currency.USD);
            Money gbp = Money.of(50.0, Currency.GBP);
            assertThatThrownBy(() -> usd.subtract(gbp))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Currency mismatch");
        }
    }

    @Nested
    @DisplayName("Comparisons")
    class Comparisons {

        @Test
        void greaterThan() {
            assertThat(Money.of(100.0, Currency.USD).isGreaterThan(Money.of(50.0, Currency.USD))).isTrue();
            assertThat(Money.of(50.0, Currency.USD).isGreaterThan(Money.of(100.0, Currency.USD))).isFalse();
        }

        @Test
        void greaterThanOrEqual() {
            Money a = Money.of(100.0, Currency.USD);
            assertThat(a.isGreaterThanOrEqual(Money.of(100.0, Currency.USD))).isTrue();
            assertThat(a.isGreaterThanOrEqual(Money.of(99.0, Currency.USD))).isTrue();
            assertThat(a.isGreaterThanOrEqual(Money.of(101.0, Currency.USD))).isFalse();
        }

        @Test
        void lessThan() {
            assertThat(Money.of(10.0, Currency.USD).isLessThan(Money.of(20.0, Currency.USD))).isTrue();
            assertThat(Money.of(20.0, Currency.USD).isLessThan(Money.of(10.0, Currency.USD))).isFalse();
        }

        @Test
        void greaterThanRejectsDifferentCurrency() {
            assertThatThrownBy(() ->
                Money.of(100.0, Currency.USD).isGreaterThan(Money.of(100.0, Currency.EUR)))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void lessThanRejectsDifferentCurrency() {
            assertThatThrownBy(() ->
                Money.of(100.0, Currency.USD).isLessThan(Money.of(100.0, Currency.EUR)))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void greaterThanOrEqualRejectsDifferentCurrency() {
            assertThatThrownBy(() ->
                Money.of(100.0, Currency.USD).isGreaterThanOrEqual(Money.of(100.0, Currency.EUR)))
                .isInstanceOf(DomainException.class);
        }

        @Test
        void isZero() {
            assertThat(Money.of(0.0, Currency.USD).isZero()).isTrue();
            assertThat(Money.of(0.01, Currency.USD).isZero()).isFalse();
        }
    }

    @Nested
    @DisplayName("Equality and toString")
    class EqualityAndToString {

        @Test
        void equalMoneyInstancesAreEqual() {
            assertThat(Money.of(100.0, Currency.USD)).isEqualTo(Money.of(100.0, Currency.USD));
        }

        @Test
        void differentAmountIsNotEqual() {
            assertThat(Money.of(100.0, Currency.USD)).isNotEqualTo(Money.of(101.0, Currency.USD));
        }

        @Test
        void differentCurrencyIsNotEqual() {
            assertThat(Money.of(100.0, Currency.USD)).isNotEqualTo(Money.of(100.0, Currency.EUR));
        }

        @Test
        void hashCodeConsistentWithEquals() {
            Money a = Money.of(100.0, Currency.USD);
            Money b = Money.of(100.0, Currency.USD);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        void toStringContainsCurrencyAndAmount() {
            assertThat(Money.of(1234.56, Currency.USD).toString()).contains("USD").contains("1234.56");
        }
    }
}
