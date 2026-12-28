package tn.esprit.marketplace.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private ResponseEntity<ProblemDetail> build(HttpStatus status, String type, String title, String message) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, message);
        problem.setType(URI.create("https://pawradise.local/errors/" + type));
        problem.setTitle(title);
        // Kept for backward compatibility with existing frontend clients reading `message`.
        problem.setProperty("message", message);
        problem.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.status(status).body(problem);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(ResourceNotFoundException e) {
        return build(HttpStatus.NOT_FOUND, "not-found", "Resource Not Found", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .collect(Collectors.joining(" ; "));
        return build(HttpStatus.BAD_REQUEST, "validation-error", "Validation Failed", message);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> badRequest(IllegalArgumentException e) {
        return build(HttpStatus.BAD_REQUEST, "bad-request", "Bad Request", e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ProblemDetail> conflict(IllegalStateException e) {
        return build(HttpStatus.CONFLICT, "conflict", "Business Rule Conflict", e.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> concurrent(OptimisticLockingFailureException e) {
        return build(
                HttpStatus.CONFLICT,
                "concurrent-modification",
                "Stock Conflict",
                "Le stock a ete modifie par une autre commande, veuillez reessayer"
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> integrity(DataIntegrityViolationException e) {
        return build(
                HttpStatus.CONFLICT,
                "data-integrity",
                "Data Integrity Violation",
                "Operation impossible : doublon ou donnees liees a d'autres elements"
        );
    }

    @ExceptionHandler(ExternalServiceException.class)
    public ResponseEntity<ProblemDetail> externalUnavailable(ExternalServiceException e) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "external-service-unavailable", "Service Unavailable", e.getMessage());
    }
}
