package com.demo.clean.usecase.port.input;

import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.domain.valueobject.Money;

import java.math.BigDecimal;

/**
 * Input Data Transfer Object for the ProcessPayment use case.
 *
 * <p>In Clean Architecture, this is the <b>Input Boundary</b> data structure.
 * It crosses the boundary between the Interface Adapters layer (Controller)
 * and the Use Cases layer (Interactor). It is deliberately primitive-friendly
 * so that the adapter layer doesn't need to know about domain types.
 *
 * <p>Note: Controllers build this object. They should NOT inject domain entities
 * directly into use cases — that would violate the dependency rule.
 */
public record ProcessPaymentCommand(
    String sourceAccountId,
    String destinationAccountId,
    BigDecimal amount,
    Currency currency
) {
    public ProcessPaymentCommand {
        if (sourceAccountId == null || sourceAccountId.isBlank())
            throw new DomainException("sourceAccountId is required");
        if (destinationAccountId == null || destinationAccountId.isBlank())
            throw new DomainException("destinationAccountId is required");
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0)
            throw new DomainException("amount must be positive");
        if (currency == null)
            throw new DomainException("currency is required");
    }

    public AccountId sourceId()      { return AccountId.of(sourceAccountId); }
    public AccountId destinationId() { return AccountId.of(destinationAccountId); }
    public Money money()             { return new Money(amount, currency); }
}
