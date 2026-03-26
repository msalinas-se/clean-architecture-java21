package com.demo.clean.usecase;

import com.demo.clean.usecase.port.input.PaymentResponse;
import com.demo.clean.usecase.port.input.ProcessPaymentCommand;

/**
 * Input Boundary — the contract that the Interface Adapters layer depends on.
 *
 * <p>In Uncle Bob's Clean Architecture, this interface is the "Input Port".
 * Controllers call this interface; they are completely decoupled from the
 * concrete Interactor implementation. This allows substituting the Interactor
 * (e.g. for testing) without changing the Controller at all.
 *
 * <p>Compare with Hexagonal Architecture: in Hexagonal, this same concept is
 * called the "Primary Port" or "Inbound Port". The naming is different, but
 * the structural role is identical — an interface defined by the application
 * core that driving adapters depend on.
 */
public interface ProcessPaymentUseCase {

    /**
     * Processes a payment from one account to another.
     *
     * @param command validated input data crossing the boundary
     * @return result of the payment processing
     * @throws com.demo.clean.domain.exception.DomainException if any business rule is violated
     */
    PaymentResponse execute(ProcessPaymentCommand command);
}
