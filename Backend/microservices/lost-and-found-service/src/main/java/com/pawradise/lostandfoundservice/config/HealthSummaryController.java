package com.pawradise.lostandfoundservice.config;

import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.actuate.endpoint.SimpleHttpCodeStatusMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Keep the existing health URL on the application port after separating Actuator.
@RestController
class HealthSummaryController {
    private final HealthEndpoint health;
    private final SimpleHttpCodeStatusMapper codes = new SimpleHttpCodeStatusMapper();

    HealthSummaryController(HealthEndpoint health) {
        this.health = health;
    }

    @GetMapping("/actuator/health")
    ResponseEntity<Map<String, String>> summary() {
        var status = health.health().getStatus();
        return ResponseEntity.status(codes.getStatusCode(status)).body(Map.of("status", status.getCode()));
    }
}
