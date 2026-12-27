package tn.esprit.gateway.apigateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.Instant;

@WebFluxTest
@Import({SecurityConfig.class, SecurityConfigTest.JwtDecoderTestConfiguration.class})
class SecurityConfigTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void requiresAuthenticationForGatewayRoutes() {
        webTestClient.get()
                .uri("/not-routed")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void permitsGetUploadsWithoutTokenButStillRequiresAuthenticationForOtherMethods() {
        webTestClient.get()
                .uri("/lost-found/api/uploads/0123456789abcdef0123456789abcdef.jpg")
                .exchange()
                .expectStatus().isNotFound();

        webTestClient.post()
                .uri("/lost-found/api/uploads")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void acceptsRequestsWithAuthenticatedJwt() {
        webTestClient.get()
                .uri("/not-routed")
                .headers(headers -> headers.setBearerAuth("mock-token"))
                .exchange()
                .expectStatus().isNotFound();
    }

    @TestConfiguration
    static class JwtDecoderTestConfiguration {

        @Bean
        ReactiveJwtDecoder reactiveJwtDecoder() {
            return token -> Mono.just(Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .subject("test-user")
                    .issuer("http://localhost:8180/realms/pawradise")
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(60))
                    .build());
        }
    }
}
