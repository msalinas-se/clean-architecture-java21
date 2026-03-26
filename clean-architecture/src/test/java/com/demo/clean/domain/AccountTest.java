package com.demo.clean.domain;

import com.demo.clean.domain.entity.Account;
import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Pure domain tests for the Account entity.
 * Tests balance management, daily limits, and invariant enforcement.
 */
@DisplayName("Account Entity")
class AccountTest {

    private static final Money INITIAL_BALANCE = Money.of(10_000.0, Currency.USD);
    private static final Money DAILY_LIMIT     = Money.of(5_000.0, Currency.USD);

    @Nested
    @DisplayName("Creation")
    class Creation {

        @Test
        void shouldCreateAccountWithBalance() {
            Account account = Account.create("owner-1", INITIAL_BALANCE, DAILY_LIMIT);

            assertThat(account.getAccountId()).isNotNull();
            assertThat(account.getOwnerId()).isEqualTo("owner-1");
            assertThat(account.getBalance()).isEqualTo(INITIAL_BALANCE);
            assertThat(account.getDailyTransferLimit()).isEqualTo(DAILY_LIMIT);
            assertThat(account.getPayments()).isEmpty();
        }

        @Test
        void shouldRejectBlankOwner() {
            assertThatThrownBy(() -> Account.create("", INITIAL_BALANCE, DAILY_LIMIT))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Owner ID is required");
        }

        @Test
        void shouldRejectNullBalance() {
            assertThatThrownBy(() -> Account.create("owner", null, DAILY_LIMIT))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Initial balance is required");
        }

        @Test
        void shouldRejectNullDailyLimit() {
            assertThatThrownBy(() -> Account.create("owner", INITIAL_BALANCE, null))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Daily limit is required");
        }

        @Test
        void shouldRejectMismatchedCurrencyBetweenBalanceAndLimit() {
            Money eurLimit = Money.of(5_000.0, Currency.EUR);
            assertThatThrownBy(() -> Account.create("owner", INITIAL_BALANCE, eurLimit))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("same currency");
        }
    }

    @Nested
    @DisplayName("Debit — Balance")
    class DebitBalance {

        @Test
        void shouldDebitSuccessfully() {
            Account account = Account.create("owner", INITIAL_BALANCE, DAILY_LIMIT);
            account.debit(Money.of(1_000.0, Currency.USD));
            assertThat(account.getBalance()).isEqualTo(Money.of(9_000.0, Currency.USD));
        }

        @Test
        void shouldDebitExactBalance() {
            Account account = Account.create("owner", Money.of(500.0, Currency.USD), DAILY_LIMIT);
            account.debit(Money.of(500.0, Currency.USD));
            assertThat(account.getBalance()).isEqualTo(Money.of(0.0, Currency.USD));
        }

        @Test
        void shouldRejectDebitExceedingBalance() {
            Account account = Account.create("owner", Money.of(100.0, Currency.USD), DAILY_LIMIT);
            assertThatThrownBy(() -> account.debit(Money.of(101.0, Currency.USD)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("INSUFFICIENT_BALANCE")
                .extracting(e -> ((DomainException) e).getErrorCode())
                .isEqualTo("INSUFFICIENT_BALANCE");
        }

        @Test
        void shouldRejectDebitWithWrongCurrency() {
            Account account = Account.create("owner", INITIAL_BALANCE, DAILY_LIMIT);
            assertThatThrownBy(() -> account.debit(Money.of(100.0, Currency.EUR)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("CURRENCY_MISMATCH");
        }

        @Test
        void hasSufficientBalanceReturnsCorrectly() {
            Account account = Account.create("owner", Money.of(500.0, Currency.USD), DAILY_LIMIT);
            assertThat(account.hasSufficientBalance(Money.of(500.0, Currency.USD))).isTrue();
            assertThat(account.hasSufficientBalance(Money.of(501.0, Currency.USD))).isFalse();
        }
    }

    @Nested
    @DisplayName("Debit — Daily Limit")
    class DebitDailyLimit {

        @Test
        void shouldRejectDebitExceedingDailyLimit() {
            Account account = Account.create("owner", Money.of(100_000.0, Currency.USD),
                Money.of(1_000.0, Currency.USD));

            assertThatThrownBy(() -> account.debit(Money.of(1_001.0, Currency.USD)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("DAILY_LIMIT_EXCEEDED");
        }

        @Test
        void shouldAccumulateDailySpentAcrossPayments() {
            Account account = Account.create("owner", Money.of(100_000.0, Currency.USD),
                Money.of(5_000.0, Currency.USD));

            // Add a completed payment from today
            Payment p = Payment.create(
                account.getAccountId(),
                AccountId.of("other"),
                Money.of(3_000.0, Currency.USD));
            p.complete();
            account.addPayment(p);

            // Now trying to debit 2_001 should fail (3000 + 2001 > 5000)
            assertThatThrownBy(() -> account.debit(Money.of(2_001.0, Currency.USD)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("DAILY_LIMIT_EXCEEDED");

            // But 2000 exactly should succeed (3000 + 2000 = 5000)
            assertThatCode(() -> account.debit(Money.of(2_000.0, Currency.USD)))
                .doesNotThrowAnyException();
        }

        @Test
        void wouldExceedDailyLimitReturnsCorrectly() {
            Account account = Account.create("owner", Money.of(100_000.0, Currency.USD),
                Money.of(1_000.0, Currency.USD));

            assertThat(account.wouldExceedDailyLimit(Money.of(999.0, Currency.USD))).isFalse();
            assertThat(account.wouldExceedDailyLimit(Money.of(1_000.0, Currency.USD))).isFalse();
            assertThat(account.wouldExceedDailyLimit(Money.of(1_001.0, Currency.USD))).isTrue();
        }

        @Test
        void failedPaymentDoesNotCountTowardDailyLimit() {
            Account account = Account.create("owner", Money.of(100_000.0, Currency.USD),
                Money.of(1_000.0, Currency.USD));

            Payment failed = Payment.create(
                account.getAccountId(), AccountId.of("other"), Money.of(900.0, Currency.USD));
            failed.fail("Test failure");
            account.addPayment(failed);

            // Failed payment shouldn't count — we should still be able to spend full limit
            assertThatCode(() -> account.debit(Money.of(1_000.0, Currency.USD)))
                .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Credit")
    class Credit {

        @Test
        void shouldCreditBalance() {
            Account account = Account.create("owner", INITIAL_BALANCE, DAILY_LIMIT);
            account.credit(Money.of(500.0, Currency.USD));
            assertThat(account.getBalance()).isEqualTo(Money.of(10_500.0, Currency.USD));
        }

        @Test
        void shouldRejectCreditWithWrongCurrency() {
            Account account = Account.create("owner", INITIAL_BALANCE, DAILY_LIMIT);
            assertThatThrownBy(() -> account.credit(Money.of(100.0, Currency.EUR)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("CURRENCY_MISMATCH");
        }
    }

    @Nested
    @DisplayName("Payments and Currency")
    class PaymentsAndCurrency {

        @Test
        void getPaymentsReturnsUnmodifiableList() {
            Account account = Account.create("owner", INITIAL_BALANCE, DAILY_LIMIT);
            assertThatThrownBy(() -> account.getPayments().add(
                Payment.create(account.getAccountId(), AccountId.of("other"),
                    Money.of(1.0, Currency.USD))))
                .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getCurrencyMatchesBalanceCurrency() {
            Account account = Account.create("owner",
                Money.of(1000.0, Currency.EUR), Money.of(500.0, Currency.EUR));
            assertThat(account.getCurrency()).isEqualTo(Currency.EUR);
        }

        @Test
        void getDailySpentReturnsZeroWithNoPayments() {
            Account account = Account.create("owner", INITIAL_BALANCE, DAILY_LIMIT);
            assertThat(account.getDailySpent()).isEqualTo(Money.of(0.0, Currency.USD));
        }
    }
}
