package tn.esprit.gateway.apigateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class FallbackController {

    @RequestMapping("/fallback/marketplace")
    public ResponseEntity<Map<String, String>> marketplaceFallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "service", "marketplace",
                        "message", "Le service Marketplace est temporairement indisponible. Veuillez réessayer plus tard."
                ));
    }

}