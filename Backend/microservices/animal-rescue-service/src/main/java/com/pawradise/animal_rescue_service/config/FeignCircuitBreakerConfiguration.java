package com.pawradise.animal_rescue_service.config;

import feign.FeignException;
import io.github.resilience4j.common.circuitbreaker.configuration.CircuitBreakerConfigCustomizer;
import org.springframework.cloud.openfeign.CircuitBreakerNameResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class FeignCircuitBreakerConfiguration {

    @Bean
    CircuitBreakerNameResolver circuitBreakerNameResolver() {
        return (feignClientName, target, method) -> feignClientName;
    }

    @Bean
    CircuitBreakerConfigCustomizer vetCareCircuitBreakerConfigCustomizer() {
        return ignoreExpectedClientErrors("vetcare-service");
    }

    @Bean
    CircuitBreakerConfigCustomizer marketplaceCircuitBreakerConfigCustomizer() {
        return ignoreExpectedClientErrors("marketplace");
    }

    @Bean
    CircuitBreakerConfigCustomizer donationCircuitBreakerConfigCustomizer() {
        return ignoreExpectedClientErrors("donation-service");
    }

    static boolean isExpectedClientError(Throwable cause) {
        return cause instanceof FeignException feignException
                && feignException.status() >= 400
                && feignException.status() < 500
                && feignException.status() != 429;
    }

    private static CircuitBreakerConfigCustomizer ignoreExpectedClientErrors(String circuitBreakerName) {
        return CircuitBreakerConfigCustomizer.of(
                circuitBreakerName,
                builder -> builder.ignoreException(FeignCircuitBreakerConfiguration::isExpectedClientError)
        );
    }
}
