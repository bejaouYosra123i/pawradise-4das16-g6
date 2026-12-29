package com.pawradise.lostandfoundservice.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Resolves the Bearer token to attach to outbound calls:
 * the current user's JWT when a request is being handled, otherwise a
 * client-credentials token for the "lost-and-found-service" service account.
 */
@Component
public class KeycloakTokenProvider {

    public static final String CLIENT_REGISTRATION_ID = "lost-and-found-service";
    public static final String SERVICE_PRINCIPAL = "lost-and-found-service";
    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_NAME_HEADER = "X-User-Name";

    private static final Logger log = LoggerFactory.getLogger(KeycloakTokenProvider.class);

    private final OAuth2AuthorizedClientManager authorizedClientManager;

    public KeycloakTokenProvider(OAuth2AuthorizedClientManager authorizedClientManager) {
        this.authorizedClientManager = authorizedClientManager;
    }

    /** Current authenticated user's JWT, if any (HTTP request thread). */
    public Optional<Jwt> currentUserJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            return Optional.of(jwtAuthentication.getToken());
        }
        return Optional.empty();
    }

    /** "Bearer <user-token>" when a user is authenticated. */
    public Optional<String> userAuthorizationHeader() {
        return currentUserJwt()
                .map(jwt -> "Bearer " + jwt.getTokenValue());
    }

    /** "Bearer <service-account-token>" via the client-credentials grant. */
    public Optional<String> serviceAuthorizationHeader() {
        OAuth2AuthorizeRequest request = OAuth2AuthorizeRequest
                .withClientRegistrationId(CLIENT_REGISTRATION_ID)
                .principal(SERVICE_PRINCIPAL)
                .build();
        OAuth2AuthorizedClient client = authorizedClientManager.authorize(request);
        if (client == null || client.getAccessToken() == null) {
            log.warn("Unable to obtain a Keycloak client-credentials token for {}", CLIENT_REGISTRATION_ID);
            return Optional.empty();
        }
        return Optional.of("Bearer " + client.getAccessToken().getTokenValue());
    }

    /** User token when available, service-account token otherwise. */
    public Optional<String> authorizationHeader() {
        return userAuthorizationHeader().or(this::serviceAuthorizationHeader);
    }
}
