package com.pawradise.lostandfoundservice.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
class TokenPropagationTest {

    @Autowired
    private CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static OAuth2AuthorizedClientManager mockServiceManager() {
        ClientRegistration registration = ClientRegistration
                .withRegistrationId(KeycloakTokenProvider.CLIENT_REGISTRATION_ID)
                .clientId(KeycloakTokenProvider.CLIENT_REGISTRATION_ID)
                .clientSecret("lostfound-secret")
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri("http://localhost:8180/realms/pawradise/protocol/openid-connect/token")
                .build();
        OAuth2AccessToken token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
                "service-token", Instant.now(), Instant.now().plusSeconds(300));
        OAuth2AuthorizedClientManager manager = mock(OAuth2AuthorizedClientManager.class);
        when(manager.authorize(any(OAuth2AuthorizeRequest.class)))
                .thenReturn(new OAuth2AuthorizedClient(registration,
                        KeycloakTokenProvider.SERVICE_PRINCIPAL, token));
        return manager;
    }

    private JwtAuthenticationToken userAuth() {
        Instant now = Instant.now();
        Jwt jwt = new Jwt("user-token", now, now.plusSeconds(300),
                Map.of("alg", "RS256"),
                Map.of("sub", "user-42",
                        "preferred_username", "testuser",
                        "realm_access", Map.of("roles", List.of("USER"))));
        return (JwtAuthenticationToken) jwtAuthenticationConverter.convert(jwt);
    }

    @Test
    void feignInterceptorForwardsUserBearerToken() {
        SecurityContextHolder.getContext().setAuthentication(userAuth());
        RequestInterceptor interceptor = new FeignTokenPropagationConfig()
                .feignAuthorizationInterceptor(new KeycloakTokenProvider(mockServiceManager()));

        RequestTemplate template = new RequestTemplate();
        interceptor.apply(template);

        assertThat(template.headers().get("Authorization")).containsExactly("Bearer user-token");
    }

    @Test
    void feignInterceptorUsesServiceAccountWhenNoUserContext() {
        SecurityContextHolder.clearContext();
        RequestInterceptor interceptor = new FeignTokenPropagationConfig()
                .feignAuthorizationInterceptor(new KeycloakTokenProvider(mockServiceManager()));

        RequestTemplate template = new RequestTemplate();
        interceptor.apply(template);

        assertThat(template.headers().get("Authorization")).containsExactly("Bearer service-token");
    }

    @Test
    void resilience4jCircuitBreakerPropagatesSecurityContextAcrossThreads() {
        SecurityContextHolder.getContext().setAuthentication(userAuth());
        String mainThread = Thread.currentThread().getName();

        String tokenSeenInsideCircuitBreaker = circuitBreakerFactory.create("security-context-test")
                .run(() -> {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    assertThat(auth).isInstanceOf(JwtAuthenticationToken.class);
                    return ((JwtAuthenticationToken) auth).getToken().getTokenValue();
                });

        assertThat(tokenSeenInsideCircuitBreaker).isEqualTo("user-token");
        // Confirm the Resilience4j executor really used a different thread
        String cbThread = circuitBreakerFactory.create("security-context-test-thread")
                .run(() -> Thread.currentThread().getName());
        assertThat(cbThread).isNotEqualTo(mainThread);
    }

    @Test
    void messagePostProcessorAddsUserHeaders() {
        SecurityContextHolder.getContext().setAuthentication(userAuth());
        SecurityHeaderMessagePostProcessor processor =
                new SecurityHeaderMessagePostProcessor(new KeycloakTokenProvider(mockServiceManager()));

        Message message = new Message("{}".getBytes(), new MessageProperties());
        processor.postProcessMessage(message);

        assertThat(message.getMessageProperties().getHeaders())
                .containsEntry("Authorization", "Bearer user-token")
                .containsEntry("X-User-Id", "user-42")
                .containsEntry("X-User-Name", "testuser");
    }

    @Test
    void messagePostProcessorUsesServiceAccountHeadersWhenNoUserContext() {
        SecurityContextHolder.clearContext();
        SecurityHeaderMessagePostProcessor processor =
                new SecurityHeaderMessagePostProcessor(new KeycloakTokenProvider(mockServiceManager()));

        Message message = new Message("{}".getBytes(), new MessageProperties());
        processor.postProcessMessage(message);

        assertThat(message.getMessageProperties().getHeaders())
                .containsEntry("Authorization", "Bearer service-token")
                .containsEntry("X-User-Id", "lost-and-found-service")
                .containsEntry("X-User-Name", "lost-and-found-service");
    }
}
