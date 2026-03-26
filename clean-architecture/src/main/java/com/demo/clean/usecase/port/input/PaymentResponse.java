package com.demo.clean.usecase.port.input;

import com.demo.clean.domain.entity.Payment;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Output Data Transfer Object — crosses the Output Boundary back to Interface Adapters.
 *
 * <p>In Uncle Bob's Clean Architecture, the Interactor writes to an Output Boundary.
 * Here we use a simple record for clarity. In a more strict implementation,
 * this would be written by the Interactor to a {@code PaymentOutputBoundary} interface
 * that the Presenter implements — enabling the Dependency Inversion on the way out.
 */
public record PaymentResponse(
    String paymentId,
    String sourceAccountId,
    String destinationAccountId,
    BigDecimal amount,
    String currency,
    String status,
    String failureReason,
    Instant createdAt,
    Instant processedAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
            payment.getPaymentId().value(),
            payment.getSourceAccountId().value(),
            payment.getDestinationAccountId().value(),
            payment.getAmount().getAmount(),
            payment.getAmount().getCurrency().name(),
            payment.getStatus().name(),
            payment.getFailureReason(),
            payment.getCreatedAt(),
            payment.getProcessedAt()
        );
    }
}
