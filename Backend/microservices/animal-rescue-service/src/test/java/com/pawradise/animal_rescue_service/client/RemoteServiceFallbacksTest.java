package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.exception.RemoteServiceException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class RemoteServiceFallbacksTest {

    @Test
    void openCircuitBreakerBecomesServiceUnavailableWithCausePreserved() {
        CallNotPermittedException cause = CallNotPermittedException.createCallNotPermittedException(
                CircuitBreaker.ofDefaults("vetcare-service"));

        RuntimeException fallback = RemoteServiceFallbacks.asException("VetCare", cause);

        RemoteServiceException unavailable = assertInstanceOf(RemoteServiceException.class, fallback);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatus());
        assertEquals("Le service VetCare est temporairement indisponible", unavailable.getMessage());
        assertSame(cause, unavailable.getCause());
    }
}
