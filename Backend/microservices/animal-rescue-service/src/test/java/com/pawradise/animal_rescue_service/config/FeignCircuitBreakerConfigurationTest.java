package com.pawradise.animal_rescue_service.config;

import feign.FeignException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeignCircuitBreakerConfigurationTest {

    @Test
    void expectedClientErrorsAreIgnoredButRateLimitsAndServerErrorsCount() {
        assertTrue(FeignCircuitBreakerConfiguration.isExpectedClientError(new TestFeignException(404)));
        assertFalse(FeignCircuitBreakerConfiguration.isExpectedClientError(new TestFeignException(429)));
        assertFalse(FeignCircuitBreakerConfiguration.isExpectedClientError(new TestFeignException(503)));
        assertFalse(FeignCircuitBreakerConfiguration.isExpectedClientError(new IllegalStateException("network failure")));
    }

    private static final class TestFeignException extends FeignException {

        private TestFeignException(int status) {
            super(status, "test");
        }
    }
}
