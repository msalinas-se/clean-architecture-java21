package com.demo.hexagonal.application.port.output;

import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.PaymentId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Output Port (Secondary Port / Driven Port) — Hexagonal Architecture.
 *
 * <p>Defined by the application layer; implemented by secondary (driven) adapters
 * in the infrastructure layer. The application core depends on this interface,
 * not on any concrete persistence technology.
 *
 * <p><b>Comparison with Clean Architecture:</b>
 * <ul>
 *   <li>Clean: {@code PaymentGateway} in {@code usecase/port/output/}</li>
 *   <li>Hexagonal: {@code PaymentRepositoryPort} in {@code application/port/output/}</li>
 * </ul>
 * Same concept, different naming. "Repository" is DDD terminology; "Gateway" is
 * Uncle Bob's preferred term to avoid DDD-specific connotations.
 */
public interface PaymentRepositoryPort {
    Payment save(Payment payment);
    Optional<Payment> findById(PaymentId id);
    List<Payment> findRecentBySourceAccount(AccountId accountId, Instant since);
}
