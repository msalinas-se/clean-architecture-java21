package com.demo.hexagonal.infrastructure.config;

import com.demo.hexagonal.application.port.input.ProcessPaymentUseCase;
import com.demo.hexagonal.application.service.ProcessPaymentService;
import com.demo.hexagonal.domain.service.FraudDetectionDomainService;
import com.demo.hexagonal.infrastructure.adapter.output.InMemoryAccountRepository;
import com.demo.hexagonal.infrastructure.adapter.output.InMemoryPaymentRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring — same role as {@code CleanArchConfig} in the other module.
 * Spring lives here, in the infrastructure layer. The domain and application layers
 * are completely unaware of Spring's existence.
 */
@Configuration
public class HexagonalConfig {

    @Bean
    public FraudDetectionDomainService fraudDetectionDomainService() {
        return new FraudDetectionDomainService();
    }

    @Bean
    public ProcessPaymentUseCase processPaymentUseCase(
            InMemoryPaymentRepository paymentRepository,
            InMemoryAccountRepository accountRepository,
            FraudDetectionDomainService fraudService) {
        return new ProcessPaymentService(paymentRepository, accountRepository, fraudService);
    }
}
