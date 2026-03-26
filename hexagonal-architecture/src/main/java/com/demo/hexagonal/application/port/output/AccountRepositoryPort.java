package com.demo.hexagonal.application.port.output;

import com.demo.hexagonal.domain.model.Account;
import com.demo.hexagonal.domain.valueobject.AccountId;

import java.util.Optional;

/** Output Port for account persistence — implemented by driven adapters. */
public interface AccountRepositoryPort {
    Optional<Account> findById(AccountId id);
    Account save(Account account);
}
