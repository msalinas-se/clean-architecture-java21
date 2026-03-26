package com.demo.clean.usecase.port.output;

import com.demo.clean.domain.entity.Account;
import com.demo.clean.domain.valueobject.AccountId;

import java.util.Optional;

/** Output Port for account persistence, owned by the Use Cases layer. */
public interface AccountGateway {
    Optional<Account> findById(AccountId id);
    Account save(Account account);
}
