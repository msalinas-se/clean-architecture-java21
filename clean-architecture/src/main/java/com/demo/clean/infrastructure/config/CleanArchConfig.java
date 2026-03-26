package com.demo.clean.infrastructure.config;

import com.demo.clean.adapter.gateway.InMemoryAccountGateway;
import com.demo.clean.adapter.gateway.InMemoryPaymentGateway;
import com.demo.clean.usecase.ProcessPaymentInteractor;
import com.demo.clean.usecase.ProcessPaymentUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring configuration — Frameworks & Drivers layer (outermost circle).
 *
 * <p>This is where we manually wire the Clean Architecture layers together.
 * Spring's DI container lives here — in the outermost layer. The inner layers
 * (Entities, Use Cases) know nothing about Spring.
 *
 * <p>Notice: we explicitly construct the Interactor by passing its dependencies.
 * This makes the dependency graph visible and keeps the Use Cases layer free
 * of Spring annotations (@Service, @Autowired), which would create a framework
 * dependency in the wrong layer.
 */
@Configuration
public class CleanArchConfig {

    @Bean
    public ProcessPaymentUseCase processPaymentUseCase(
            InMemoryPaymentGateway paymentGateway,
            InMemoryAccountGateway accountGateway) {
        return new ProcessPaymentInteractor(paymentGateway, accountGateway, paymentGateway);
    }
}
