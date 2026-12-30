package com.pawradise.lostandfoundservice.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Public health/docs and uploaded photos (<img> tags cannot send a Bearer header)
                        .requestMatchers("/actuator/health/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                            .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/uploads/{filename}").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/reports", "/api/reports/{id:[0-9]+}", "/api/reports/search", "/api/lost-reports", "/api/lost-reports/{id:[0-9]+}", "/api/lost-reports/urgent", "/api/found-reports", "/api/found-reports/{id:[0-9]+}").permitAll()
                        // Use the actual listening port, independent of forwarded headers.
                        .requestMatchers(HttpMethod.GET, "/actuator/prometheus")
                            .access((authentication, context) -> new AuthorizationDecision(
                                    context.getRequest().getLocalPort() == environment.getProperty(
                                            "local.management.port", Integer.class, -1)))
                        .requestMatchers("/actuator/**").denyAll()
                        // Decisions affecting another user or a downstream staff operation.
                        .requestMatchers(HttpMethod.POST, "/api/claims/*/verify",
                                "/api/found-reports/*/transfer-to-adoption").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/claims/*/accept", "/api/claims/*/reject",
                                "/api/matches/*/confirm", "/api/matches/*/reject", "/api/reports/*/handover")
                            .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/matches/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/lost-reports/**", "/api/found-reports/**")
                            .hasRole("ADMIN")
                        .anyRequest().hasAnyRole("USER", "ADMIN"))
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Unauthorized", "A valid Bearer token is required"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                                        "Forbidden", "You do not have permission to perform this action")))
                .build();
    }

    /**
     * Builds the decoder directly from the JWK set URI. Contrary to issuer-uri discovery
     * (JwtDecoders.fromIssuerLocation), no network call happens at startup, so the service
     * boots even when Keycloak is briefly unavailable. Only the iss claim is validated
     * in addition to the standard timestamp checks.
     */
    @Bean
    JwtDecoder jwtDecoder(
            @Value("${keycloak.jwk-set-uri}") String jwkSetUri,
            @Value("${keycloak.issuer-uri}") String issuerUri) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> validator = JwtValidators.createDefaultWithIssuer(issuerUri);
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>();
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");

            if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> roles) {
                for (Object role : roles) {
                    if (role instanceof String roleName) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName));
                    }
                }
            }
            return authorities;
        });
        return converter;
    }

    private static void writeJsonError(HttpServletResponse response, int status, String error, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        OBJECT_MAPPER.writeValue(response.getOutputStream(), Map.of(
                "status", status,
                "error", error,
                "message", message));
    }
}
