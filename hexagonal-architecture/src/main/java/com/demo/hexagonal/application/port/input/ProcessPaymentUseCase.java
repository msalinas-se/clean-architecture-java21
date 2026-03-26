package com.demo.hexagonal.application.port.input;

import com.demo.hexagonal.domain.valueobject.Currency;

import java.math.BigDecimal;

/**
 * Input Port (Primary Port / Driving Port) — Hexagonal Architecture.
 *
 * <p>This is the contract that primary adapters (REST, CLI, message consumers)
 * use to drive the application. It belongs to the application layer, not the domain.
 *
 * <p><b>Comparison with Clean Architecture:</b>
 * <ul>
 *   <li>Clean: {@code ProcessPaymentUseCase} interface in {@code usecase/} package</li>
 *   <li>Hexagonal: {@code ProcessPaymentUseCase} interface in {@code application/port/input/}</li>
 * </ul>
 * The concept is identical. The naming convention and package location are the differences.
 * Hexagonal is explicit about "input" vs "output" ports; Clean Architecture is explicit
 * about "Input Boundary" vs "Output Boundary".
 */
public interface ProcessPaymentUseCase {
    PaymentResult processPayment(Command command);

    record Command(String sourceAccountId, String destinationAccountId, BigDecimal amount, Currency currency) {}

    record PaymentResult(String paymentId, String status, String failureReason, BigDecimal amount, String currency) {}
}
