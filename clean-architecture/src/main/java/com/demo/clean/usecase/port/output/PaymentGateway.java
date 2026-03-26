package com.demo.clean.usecase.port.output;

import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.valueobject.PaymentId;

import java.util.Optional;

/**
 * Output Port (Gateway interface) defined by the Use Cases layer.
 *
 * <p>Critical: this interface is OWNED by the Use Cases layer, not by the
 * Infrastructure layer that implements it. This is how the Dependency Rule
 * is enforced — the Use Case depends on this abstraction, and the outer layer
 * (Gateway implementation) depends inward on the same abstraction.
 *
 * <p>In Clean Architecture terminology, this is the "Enterprise Service Interface"
 * or "Data Access Interface". Some call it "Repository" (DDD term) — Uncle Bob
 * prefers "Gateway" to avoid confusion with DDD patterns.
 */
public interface PaymentGateway {
    Payment save(Payment payment);
    Optional<Payment> findById(PaymentId id);
}
