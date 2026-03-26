package com.demo.hexagonal.domain;

import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.valueobject.Currency;
import com.demo.hexagonal.domain.valueobject.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.*;

/**
 * Money tests — hexagonal module.
 * Identical coverage to the clean-architecture version: same domain rules.
 * This demonstrates that domain tests are PORTABLE between architectural styles.
 */
@DisplayName("Money — Hexagonal")
class MoneyTest {

    @Nested @DisplayName("Construction") class Construction {
        @Test void validMoney() {
            Money m = Money.of(100.0, Currency.USD);
            assertThat(m.getAmount()).isEqualByComparingTo("100.00");
            assertThat(m.getCurrency()).isEqualTo(Currency.USD);
        }
        @Test void allowsZero() { assertThat(Money.of(0.0, Currency.USD).isZero()).isTrue(); }
        @Test void normalizesScale() { assertThat(new Money(new BigDecimal("100.999"), Currency.USD).getAmount()).isEqualByComparingTo("101.00"); }
        @Test void rejectsNegative() { assertThatThrownBy(() -> Money.of(-1.0, Currency.USD)).isInstanceOf(DomainException.class); }
        @Test void rejectsNullAmount() { assertThatThrownBy(() -> new Money(null, Currency.USD)).isInstanceOf(NullPointerException.class); }
        @Test void rejectsNullCurrency() { assertThatThrownBy(() -> new Money(BigDecimal.ONE, null)).isInstanceOf(NullPointerException.class); }
        @Test void fromString() { assertThat(Money.of("1234.56", Currency.EUR).getAmount()).isEqualByComparingTo("1234.56"); }
    }

    @Nested @DisplayName("Arithmetic") class Arithmetic {
        @Test void add() { assertThat(Money.of(100.0, Currency.USD).add(Money.of(50.0, Currency.USD))).isEqualTo(Money.of(150.0, Currency.USD)); }
        @Test void subtract() { assertThat(Money.of(100.0, Currency.USD).subtract(Money.of(30.0, Currency.USD))).isEqualTo(Money.of(70.0, Currency.USD)); }
        @Test void subtractGoesNegative() { assertThatThrownBy(() -> Money.of(10.0, Currency.USD).subtract(Money.of(20.0, Currency.USD))).isInstanceOf(DomainException.class); }
        @Test void multiply() { assertThat(Money.of(25.0, Currency.USD).multiply(4)).isEqualTo(Money.of(100.0, Currency.USD)); }
        @Test void addCurrencyMismatch() { assertThatThrownBy(() -> Money.of(1.0, Currency.USD).add(Money.of(1.0, Currency.EUR))).isInstanceOf(DomainException.class); }
        @Test void subtractCurrencyMismatch() { assertThatThrownBy(() -> Money.of(1.0, Currency.USD).subtract(Money.of(1.0, Currency.GBP))).isInstanceOf(DomainException.class); }
    }

    @Nested @DisplayName("Comparisons") class Comparisons {
        @Test void greaterThan() { assertThat(Money.of(100.0, Currency.USD).isGreaterThan(Money.of(50.0, Currency.USD))).isTrue(); }
        @Test void greaterThanFalse() { assertThat(Money.of(50.0, Currency.USD).isGreaterThan(Money.of(100.0, Currency.USD))).isFalse(); }
        @Test void greaterThanOrEqual() { assertThat(Money.of(100.0, Currency.USD).isGreaterThanOrEqual(Money.of(100.0, Currency.USD))).isTrue(); }
        @Test void greaterThanOrEqualFalse() { assertThat(Money.of(99.0, Currency.USD).isGreaterThanOrEqual(Money.of(100.0, Currency.USD))).isFalse(); }
        @Test void lessThan() { assertThat(Money.of(10.0, Currency.USD).isLessThan(Money.of(20.0, Currency.USD))).isTrue(); }
        @Test void lessThanFalse() { assertThat(Money.of(20.0, Currency.USD).isLessThan(Money.of(10.0, Currency.USD))).isFalse(); }
        @Test void greaterThanCurrencyMismatch() { assertThatThrownBy(() -> Money.of(1.0, Currency.USD).isGreaterThan(Money.of(1.0, Currency.EUR))).isInstanceOf(DomainException.class); }
        @Test void lessThanCurrencyMismatch() { assertThatThrownBy(() -> Money.of(1.0, Currency.USD).isLessThan(Money.of(1.0, Currency.EUR))).isInstanceOf(DomainException.class); }
        @Test void greaterThanOrEqualCurrencyMismatch() { assertThatThrownBy(() -> Money.of(1.0, Currency.USD).isGreaterThanOrEqual(Money.of(1.0, Currency.EUR))).isInstanceOf(DomainException.class); }
        @Test void isZero() { assertThat(Money.of(0.0, Currency.USD).isZero()).isTrue(); assertThat(Money.of(0.01, Currency.USD).isZero()).isFalse(); }
    }

    @Nested @DisplayName("Equality") class EqualityTests {
        @Test void equalInstances() { assertThat(Money.of(100.0, Currency.USD)).isEqualTo(Money.of(100.0, Currency.USD)); }
        @Test void differentAmount() { assertThat(Money.of(100.0, Currency.USD)).isNotEqualTo(Money.of(101.0, Currency.USD)); }
        @Test void differentCurrency() { assertThat(Money.of(100.0, Currency.USD)).isNotEqualTo(Money.of(100.0, Currency.EUR)); }
        @Test void hashCodeConsistent() { assertThat(Money.of(100.0, Currency.USD).hashCode()).isEqualTo(Money.of(100.0, Currency.USD).hashCode()); }
        @Test void toStringContents() { assertThat(Money.of(1234.56, Currency.USD).toString()).contains("USD").contains("1234.56"); }
    }
}
