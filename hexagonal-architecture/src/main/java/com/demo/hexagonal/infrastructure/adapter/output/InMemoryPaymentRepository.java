package com.demo.hexagonal.infrastructure.adapter.output;

import com.demo.hexagonal.application.port.output.PaymentRepositoryPort;
import com.demo.hexagonal.domain.model.Payment;
import com.demo.hexagonal.domain.valueobject.AccountId;
import com.demo.hexagonal.domain.valueobject.PaymentId;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Secondary Adapter (Driven Adapter) — implements the Output Port.
 *
 * <p>In Hexagonal Architecture: "Secondary/Driven adapter" in infrastructure/adapter/output/
 * In Clean Architecture: "Gateway implementation" in adapter/gateway/
 *
 * <p>Both implement an interface defined by the application core.
 * Both live in the outermost layer. Both are swappable without touching the domain.
 */
@Component
public class InMemoryPaymentRepository implements PaymentRepositoryPort {

    private final Map<String, Payment> store = new ConcurrentHashMap<>();

    @Override
    public Payment save(Payment payment) {
        store.put(payment.getPaymentId().value(), payment);
        return payment;
    }

    @Override
    public Optional<Payment> findById(PaymentId id) {
        return Optional.ofNullable(store.get(id.value()));
    }

    @Override
    public List<Payment> findRecentBySourceAccount(AccountId accountId, Instant since) {
        return store.values().stream()
            .filter(p -> p.getSourceAccountId().equals(accountId))
            .filter(p -> p.getCreatedAt().isAfter(since))
            .filter(p -> !p.isFailed())
            .toList();
    }
}
