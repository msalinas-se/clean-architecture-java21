package com.demo.clean.adapter.controller;

import com.demo.clean.domain.exception.DomainException;
import com.demo.clean.domain.valueobject.Currency;
import com.demo.clean.usecase.ProcessPaymentUseCase;
import com.demo.clean.usecase.port.input.PaymentResponse;
import com.demo.clean.usecase.port.input.ProcessPaymentCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * REST Controller — Interface Adapter (third circle in Clean Architecture).
 *
 * <p>This adapter's only job is translation:
 * <ul>
 *   <li>HTTP request  → {@link ProcessPaymentCommand} (crossing the Input Boundary)</li>
 *   <li>{@link PaymentResponse} → HTTP response (crossing the Output Boundary)</li>
 *   <li>{@link DomainException} → RFC 7807 ProblemDetail</li>
 * </ul>
 *
 * <p>The Controller depends on {@link ProcessPaymentUseCase} (the Input Boundary interface),
 * NOT on {@code ProcessPaymentInteractor}. This is the Dependency Inversion Principle
 * in action — the Controller doesn't know which interactor it's calling.
 */
@RestController
@RequestMapping("/clean/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final ProcessPaymentUseCase processPaymentUseCase;

    @PostMapping
    public PaymentResponse processPayment(@RequestBody PaymentRequest request) {
        ProcessPaymentCommand command = new ProcessPaymentCommand(
            request.sourceAccountId(),
            request.destinationAccountId(),
            request.amount(),
            request.currency()
        );
        return processPaymentUseCase.execute(command);
    }

    @ExceptionHandler(DomainException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public ProblemDetail handleDomainException(DomainException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        problem.setTitle("Payment Processing Error");
        problem.setProperty("errorCode", e.getErrorCode());
        return problem;
    }

    public record PaymentRequest(
        String sourceAccountId,
        String destinationAccountId,
        BigDecimal amount,
        Currency currency
    ) {}
}
