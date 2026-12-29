package com.pawradise.lostandfoundservice.security;

import feign.RequestInterceptor;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;

import java.util.concurrent.Executors;

/**
 * Global token propagation for all OpenFeign clients (VetCare, Adoption, Animal Rescue).
 */
@Configuration(proxyBeanMethods = false)
public class FeignTokenPropagationConfig {

    /**
     * Applied to every Feign client in the application.
     * Uses the caller's JWT when available, otherwise the service-account token.
     */
    @Bean
    RequestInterceptor feignAuthorizationInterceptor(KeycloakTokenProvider tokenProvider) {
        return requestTemplate -> tokenProvider.authorizationHeader()
                .ifPresent(header -> requestTemplate.header(HttpHeaders.AUTHORIZATION, header));
    }

    /**
     * Spring Cloud OpenFeign's circuit breaker submits the Feign invocation to a
     * Resilience4j thread pool. Feign propagates RequestContextHolder to that thread
     * but NOT SecurityContextHolder, so the interceptor would see an empty context
     * and silently fall back to the service account (losing the user identity).
     * Decorating the executor with DelegatingSecurityContextExecutorService carries
     * the SecurityContext across the thread boundary and clears it afterwards.
     */
    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> circuitBreakerSecurityContextCustomizer() {
        return factory -> factory.configureExecutorService(
                new DelegatingSecurityContextExecutorService(Executors.newCachedThreadPool()));
    }
}
