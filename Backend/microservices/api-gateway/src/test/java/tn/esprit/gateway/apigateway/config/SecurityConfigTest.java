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
    void allowsPublicMarketplaceCatalogAndSwaggerRoutesWithoutJwt() {
        for (String uri : new String[]{
                "/marketplace/api/products",
                "/marketplace/api/products/1",
                "/marketplace/api/categories",
                "/marketplace/api/categories/1",
                "/marketplace/v3/api-docs",
                "/donation/v3/api-docs",
                "/v3/api-docs/swagger-config"
        }) {
            webTestClient.get()
                    .uri(uri)
                    .exchange()
                    .expectStatus().isNotFound();
        }
    }

    @Test
    void requiresAuthenticationForPrivateAndMutatingMarketplaceRoutes() {
        for (String uri : new String[]{
                "/marketplace/api/products/recommendations/42",
                "/marketplace/api/cart/test-user",
                "/marketplace/api/orders/user/test-user",
                "/marketplace/api/sellers",
                "/marketplace/api/sellers/me",
                "/marketplace/api/coupons",
                "/marketplace/api/deliveries/orders/1"
        }) {
            webTestClient.get()
                    .uri(uri)
                    .exchange()
                    .expectStatus().isUnauthorized();
        }

        webTestClient.post()
                .uri("/marketplace/api/products")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.post()
                .uri("/marketplace/api/categories")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.delete()
                .uri("/marketplace/api/products/1")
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

    @Test
    void allowsSwaggerUiAndAnimalRescueOpenApiWithoutJwt() {
        webTestClient.get()
                .uri("/swagger-ui/index.html")
                .exchange()
                .expectStatus().isNotFound();

        webTestClient.get()
                .uri("/rescue/v3/api-docs")
                .exchange()
                .expectStatus().isNotFound();

        webTestClient.get()
                .uri("/rescue/api/rescue/missions")
                .exchange()
                .expectStatus().isNotFound();

        webTestClient.get()
                .uri("/rescue/api/rescue/missions/1")
                .exchange()
                .expectStatus().isNotFound();

        webTestClient.post()
                .uri("/rescue/api/rescue/missions")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get()
                .uri("/rescue/api/rescue/requests")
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
    void allowsPublicReportsButProtectsCaseActions() {
        for (String path : new String[]{"/lost-found/api/reports", "/lost-found/api/reports/search",
                "/lost-found/api/reports/1", "/lost-found/api/lost-reports/urgent",
                "/lost-found/api/found-reports/1"}) {
            webTestClient.get().uri(path).exchange().expectStatus().isNotFound();
        }
        for (String path : new String[]{"/lost-found/api/reports/nearby",
                "/lost-found/api/reports/1/claims", "/lost-found/api/reports/1/sightings",
                "/lost-found/api/uploads/private/owner/file.jpg"}) {
            webTestClient.get().uri(path).exchange().expectStatus().isUnauthorized();
        }
        webTestClient.post().uri("/lost-found/api/lost-reports").exchange().expectStatus().isUnauthorized();
        webTestClient.post().uri("/lost-found/api/reports/1/claims").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void allowsLostFoundOpenApiWithoutJwt() {
        webTestClient.get()
                .uri("/lost-found/v3/api-docs")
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
