package com.demo.hexagonal.domain;

import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.model.Account;
import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.Currency;
import com.demo.hexagonal.domain.valueobject.Money;
import org.junit.jupiter.api.*;

import static org.assertj.core.api.Assertions.*;

@DisplayName("Account — Hexagonal")
class AccountTest {

    private static final Money BALANCE = Money.of(10_000.0, Currency.USD);
    private static final Money LIMIT   = Money.of(5_000.0, Currency.USD);

    @Nested @DisplayName("Creation") class Creation {
        @Test void valid() { Account a = Account.create("owner", BALANCE, LIMIT); assertThat(a.getBalance()).isEqualTo(BALANCE); }
        @Test void blankOwner() { assertThatThrownBy(() -> Account.create("", BALANCE, LIMIT)).isInstanceOf(DomainException.class); }
        @Test void nullBalance() { assertThatThrownBy(() -> Account.create("o", null, LIMIT)).isInstanceOf(DomainException.class); }
        @Test void nullLimit() { assertThatThrownBy(() -> Account.create("o", BALANCE, null)).isInstanceOf(DomainException.class); }
        @Test void currencyMismatch() { assertThatThrownBy(() -> Account.create("o", BALANCE, Money.of(100.0, Currency.EUR))).isInstanceOf(DomainException.class).hasMessageContaining("same currency"); }
    }

    @Nested @DisplayName("Debit") class DebitTests {
        @Test void success() { Account a = Account.create("o", BALANCE, LIMIT); a.debit(Money.of(1_000.0, Currency.USD)); assertThat(a.getBalance()).isEqualTo(Money.of(9_000.0, Currency.USD)); }
        @Test void exact() { Account a = Account.create("o", Money.of(500.0, Currency.USD), LIMIT); a.debit(Money.of(500.0, Currency.USD)); assertThat(a.getBalance().isZero()).isTrue(); }
        @Test void insufficientBalance() { Account a = Account.create("o", Money.of(100.0, Currency.USD), LIMIT); assertThatThrownBy(() -> a.debit(Money.of(101.0, Currency.USD))).isInstanceOf(DomainException.class).hasMessageContaining("INSUFFICIENT_BALANCE"); }
        @Test void currencyMismatch() { Account a = Account.create("o", BALANCE, LIMIT); assertThatThrownBy(() -> a.debit(Money.of(1.0, Currency.EUR))).isInstanceOf(DomainException.class).hasMessageContaining("CURRENCY_MISMATCH"); }
        @Test void exceedsDailyLimit() {
            Account a = Account.create("o", Money.of(100_000.0, Currency.USD), Money.of(1_000.0, Currency.USD));
            assertThatThrownBy(() -> a.debit(Money.of(1_001.0, Currency.USD))).isInstanceOf(DomainException.class).hasMessageContaining("DAILY_LIMIT_EXCEEDED");
        }
        @Test void accumulatedDailySpent() {
            Account a = Account.create("o", Money.of(100_000.0, Currency.USD), Money.of(5_000.0, Currency.USD));
            Payment p = Payment.create(a.getAccountId(), AccountId.of("dst"), Money.of(3_000.0, Currency.USD)); p.complete(); a.addPayment(p);
            assertThatThrownBy(() -> a.debit(Money.of(2_001.0, Currency.USD))).isInstanceOf(DomainException.class);
            assertThatCode(() -> a.debit(Money.of(2_000.0, Currency.USD))).doesNotThrowAnyException();
        }
        @Test void hasSufficientBalance() {
            Account a = Account.create("o", Money.of(500.0, Currency.USD), LIMIT);
            assertThat(a.hasSufficientBalance(Money.of(500.0, Currency.USD))).isTrue();
            assertThat(a.hasSufficientBalance(Money.of(501.0, Currency.USD))).isFalse();
        }
        @Test void wouldExceedDailyLimit() {
            Account a = Account.create("o", Money.of(100_000.0, Currency.USD), Money.of(1_000.0, Currency.USD));
            assertThat(a.wouldExceedDailyLimit(Money.of(1_001.0, Currency.USD))).isTrue();
            assertThat(a.wouldExceedDailyLimit(Money.of(1_000.0, Currency.USD))).isFalse();
        }
        @Test void failedPaymentNotCountedToLimit() {
            Account a = Account.create("o", Money.of(100_000.0, Currency.USD), Money.of(1_000.0, Currency.USD));
            Payment p = Payment.create(a.getAccountId(), AccountId.of("dst"), Money.of(900.0, Currency.USD)); p.fail("test"); a.addPayment(p);
            assertThatCode(() -> a.debit(Money.of(1_000.0, Currency.USD))).doesNotThrowAnyException();
        }
    }

    @Nested @DisplayName("Credit") class CreditTests {
        @Test void success() { Account a = Account.create("o", BALANCE, LIMIT); a.credit(Money.of(500.0, Currency.USD)); assertThat(a.getBalance()).isEqualTo(Money.of(10_500.0, Currency.USD)); }
        @Test void currencyMismatch() { Account a = Account.create("o", BALANCE, LIMIT); assertThatThrownBy(() -> a.credit(Money.of(1.0, Currency.EUR))).isInstanceOf(DomainException.class).hasMessageContaining("CURRENCY_MISMATCH"); }
    }

    @Nested @DisplayName("Queries") class Queries {
        @Test void paymentsUnmodifiable() {
            Account a = Account.create("o", BALANCE, LIMIT);
            assertThatThrownBy(() -> a.getPayments().add(Payment.create(a.getAccountId(), AccountId.of("d"), Money.of(1.0, Currency.USD)))).isInstanceOf(UnsupportedOperationException.class);
        }
        @Test void getCurrency() { Account a = Account.create("o", Money.of(100.0, Currency.EUR), Money.of(100.0, Currency.EUR)); assertThat(a.getCurrency()).isEqualTo(Currency.EUR); }
        @Test void getDailySpentZero() { Account a = Account.create("o", BALANCE, LIMIT); assertThat(a.getDailySpent().isZero()).isTrue(); }
    }
}
