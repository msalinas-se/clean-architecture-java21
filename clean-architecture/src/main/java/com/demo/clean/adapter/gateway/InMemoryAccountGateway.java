package com.demo.clean.adapter.gateway;

import com.demo.clean.domain.entity.Account;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;
import com.demo.clean.usecase.port.output.AccountGateway;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory account store. Pre-seeded with test accounts for demo. */
@Component
public class InMemoryAccountGateway implements AccountGateway {

    private final Map<String, Account> store = new ConcurrentHashMap<>();

    public InMemoryAccountGateway() {
        seed();
    }

    @Override
    public Optional<Account> findById(AccountId id) {
        return Optional.ofNullable(store.get(id.value()));
    }

    @Override
    public Account save(Account account) {
        store.put(account.getAccountId().value(), account);
        return account;
    }

    private void seed() {
        Account alice = Account.create("alice", Money.of(50_000.0, Currency.USD), Account.DEFAULT_DAILY_LIMIT);
        Account bob   = Account.create("bob",   Money.of(25_000.0, Currency.USD), Account.DEFAULT_DAILY_LIMIT);

        // Use fixed IDs so demos are repeatable
        store.put("acct-alice", Account.reconstitute(
            AccountId.of("acct-alice"), "alice", Money.of(50_000.0, Currency.USD),
            Account.DEFAULT_DAILY_LIMIT, alice.getPayments(), alice.getCreatedAt()));
        store.put("acct-bob", Account.reconstitute(
            AccountId.of("acct-bob"), "bob", Money.of(25_000.0, Currency.USD),
            Account.DEFAULT_DAILY_LIMIT, bob.getPayments(), bob.getCreatedAt()));
    }
}
