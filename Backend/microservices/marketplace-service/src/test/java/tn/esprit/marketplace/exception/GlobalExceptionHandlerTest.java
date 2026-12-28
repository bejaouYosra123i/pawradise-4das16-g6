package tn.esprit.marketplace.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsResourceNotFoundTo404() {
        var response = handler.notFound(new ResourceNotFoundException("Product not found"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(404, response.getBody().status());
        assertEquals("Product not found", response.getBody().message());
    }

    @Test
    void mapsIllegalArgumentTo400() {
        var response = handler.badRequest(new IllegalArgumentException("Invalid quantity"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().status());
    }

    @Test
    void mapsStateAndConcurrencyAndIntegrityExceptionsTo409() {
        assertEquals(HttpStatus.CONFLICT,
                handler.conflict(new IllegalStateException("Already paid")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.concurrent(new OptimisticLockingFailureException("Version mismatch")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.integrity(new DataIntegrityViolationException("Duplicate key")).getStatusCode());
    }

    @Test
    void mapsExternalServiceExceptionTo503() {
        var response = handler.externalUnavailable(new ExternalServiceException("Adoption service unavailable"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(503, response.getBody().status());
    }
}
