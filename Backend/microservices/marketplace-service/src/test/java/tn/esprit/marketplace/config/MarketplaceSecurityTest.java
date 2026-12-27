package tn.esprit.marketplace.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MarketplaceSecurityTest.StubController.class)
@Import({
        SecurityConfig.class,
        MarketplaceSecurityTest.JwtDecoderTestConfig.class,
        MarketplaceSecurityTest.StubController.class
})
class MarketplaceSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void allowsPublicCatalogAndDocumentationEndpointsWithoutJwt() throws Exception {
        for (String uri : new String[]{
                "/api/products",
                "/api/products/1",
                "/api/categories",
                "/api/categories/1",
                "/v3/api-docs",
                "/swagger-ui.html",
                "/actuator/health",
                "/actuator/prometheus"
        }) {
            mockMvc.perform(get(uri))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void rejectsPrivateAndMutatingEndpointsWithoutJwtWith401() throws Exception {
        mockMvc.perform(get("/api/sellers"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/products/recommendations/42"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/cart/buyer-1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/orders/user/buyer-1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesRoleBasedAccessControlWith403ForWrongRole() throws Exception {
        // BUYER cannot list all sellers (ADMIN) or create products (SELLER)
        mockMvc.perform(get("/api/sellers")
                        .header("Authorization", "Bearer buyer-token"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("Authorization", "Bearer buyer-token"))
                .andExpect(status().isForbidden());

        // SELLER cannot access ADMIN endpoint /api/sellers
        mockMvc.perform(get("/api/sellers")
                        .header("Authorization", "Bearer seller-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void permitsEndpointsWhenJwtContainsRequiredRealmRole() throws Exception {
        mockMvc.perform(get("/api/products/recommendations/42")
                        .header("Authorization", "Bearer buyer-token"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("Authorization", "Bearer seller-token"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/sellers")
                        .header("Authorization", "Bearer admin-token"))
                .andExpect(status().isOk());
    }

    @RestController
    public static class StubController {
        @GetMapping("/api/products")
        String products() { return "[]"; }

        @GetMapping("/api/products/{id}")
        String product(@PathVariable Long id) { return "{}"; }

        @GetMapping("/api/categories")
        String categories() { return "[]"; }

        @GetMapping("/api/categories/{id}")
        String category(@PathVariable Long id) { return "{}"; }

        @GetMapping("/v3/api-docs")
        String apiDocs() { return "{}"; }

        @GetMapping("/swagger-ui.html")
        String swaggerUi() { return "ok"; }

        @GetMapping("/actuator/health")
        String health() { return "UP"; }

        @GetMapping("/actuator/prometheus")
        String prometheus() { return "ok"; }

        @GetMapping("/api/sellers")
        String sellers() { return "[]"; }

        @GetMapping("/api/products/recommendations/{animalId}")
        String recommendations(@PathVariable Long animalId) { return "{}"; }

        @GetMapping("/api/cart/{userId}")
        String cart(@PathVariable String userId) { return "{}"; }

        @GetMapping("/api/orders/user/{userId}")
        String orders(@PathVariable String userId) { return "[]"; }

        @PostMapping("/api/products")
        String createProduct() { return "{}"; }
    }

    @TestConfiguration
    static class JwtDecoderTestConfig {

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                String role = switch (token) {
                    case "buyer-token" -> "BUYER";
                    case "seller-token" -> "SELLER";
                    case "admin-token" -> "ADMIN";
                    default -> throw new IllegalArgumentException("Unknown test token: " + token);
                };
                return Jwt.withTokenValue(token)
                        .header("alg", "none")
                        .subject(role.toLowerCase() + "-1")
                        .issuer("http://localhost:8180/realms/pawradise")
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plusSeconds(60))
                        .claim("realm_access", Map.of("roles", List.of(role)))
                        .build();
            };
        }
    }
}
