package com.demo.hexagonal.infrastructure.adapter.input;

import com.demo.hexagonal.application.port.input.ProcessPaymentUseCase;
import com.demo.hexagonal.domain.exception.DomainException;
import com.demo.hexagonal.domain.valueobject.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * Primary Adapter (Driving Adapter) — translates HTTP to Input Port calls.
 *
 * <p>In Hexagonal Architecture, this is an "Inbound Adapter" or "Primary Adapter"
 * that drives the application by calling the Input Port.
 *
 * <p>Compare with Clean Architecture: this role is played by the "Controller"
 * in the "Interface Adapters" layer. Same responsibility, different name and location.
 *
 * <p>The adapter knows about Spring (HTTP, Jackson, etc.) — the application core doesn't.
 */
@RestController
@RequestMapping("/hexagonal/payments")
@RequiredArgsConstructor
public class PaymentRestAdapter {

    private final ProcessPaymentUseCase processPaymentUseCase;

    @PostMapping
    public ProcessPaymentUseCase.PaymentResult processPayment(@RequestBody PaymentRequest request) {
        return processPaymentUseCase.processPayment(
            new ProcessPaymentUseCase.Command(
                request.sourceAccountId(),
                request.destinationAccountId(),
                request.amount(),
                request.currency()
            )
        );
    }

    @ExceptionHandler(DomainException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public ProblemDetail handleDomainException(DomainException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        problem.setTitle("Payment Processing Error");
        problem.setProperty("errorCode", e.getErrorCode());
        return problem;
    }

    public record PaymentRequest(String sourceAccountId, String destinationAccountId,
                                  BigDecimal amount, Currency currency) {}
}
