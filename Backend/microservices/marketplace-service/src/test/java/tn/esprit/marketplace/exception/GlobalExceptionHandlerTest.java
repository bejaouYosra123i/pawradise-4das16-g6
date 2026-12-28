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
    void mapsResourceNotFoundTo404ProblemDetail() {
        var response = handler.notFound(new ResourceNotFoundException("Product not found"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(404, response.getBody().getStatus());
        assertEquals("Resource Not Found", response.getBody().getTitle());
        assertEquals("Product not found", response.getBody().getDetail());
        assertNotNull(response.getBody().getProperties());
        assertEquals("Product not found", response.getBody().getProperties().get("message"));
        assertNotNull(response.getBody().getProperties().get("timestamp"));
    }

    @Test
    void mapsIllegalArgumentTo400ProblemDetail() {
        var response = handler.badRequest(new IllegalArgumentException("Invalid quantity"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().getStatus());
        assertEquals("Bad Request", response.getBody().getTitle());
        assertEquals("Invalid quantity", response.getBody().getDetail());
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
    void mapsExternalServiceExceptionTo503ProblemDetail() {
        var response = handler.externalUnavailable(new ExternalServiceException("Adoption service unavailable"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(503, response.getBody().getStatus());
        assertEquals("Service Unavailable", response.getBody().getTitle());
        assertEquals("Adoption service unavailable", response.getBody().getDetail());
    }
}
