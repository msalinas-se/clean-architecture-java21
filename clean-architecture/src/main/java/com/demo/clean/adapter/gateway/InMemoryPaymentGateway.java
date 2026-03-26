package com.demo.clean.adapter.gateway;

import com.demo.clean.domain.entity.Payment;
import com.demo.clean.domain.valueobject.AccountId;
import com.demo.clean.domain.valueobject.PaymentId;
import com.demo.clean.usecase.port.output.FraudDetectionGateway;
import com.demo.clean.usecase.port.output.PaymentGateway;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory implementation of PaymentGateway + FraudDetectionGateway.
 *
 * <p>Lives in the Interface Adapters layer — the third circle in Clean Architecture.
 * Implements the Output Ports defined by the Use Cases layer.
 * Spring annotations are allowed HERE (not in domain or use case layers).
 *
 * <p>Production replacement: JpaPaymentGateway that wraps a Spring Data JPA repository.
 */
@Component
public class InMemoryPaymentGateway implements PaymentGateway, FraudDetectionGateway {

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
    public List<Payment> getRecentPayments(AccountId accountId, int windowSeconds) {
        Instant cutoff = Instant.now().minusSeconds(windowSeconds);
        return store.values().stream()
            .filter(p -> p.getSourceAccountId().equals(accountId))
            .filter(p -> p.getCreatedAt().isAfter(cutoff))
            .filter(p -> !p.isFailed())
            .toList();
    }
}
