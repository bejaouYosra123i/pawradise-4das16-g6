package com.pawradise.vetcare.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info", "/actuator/prometheus").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Called by other services without a token. The gateway still requires one.
                        .requestMatchers(HttpMethod.GET,
                                "/api/vetcare/animals/*/medical-record",
                                "/api/vetcare/animals/*/vaccination-status").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/vetcare/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/vetcare/treatment-estimates").authenticated()
                        .requestMatchers(HttpMethod.POST,
                                "/api/vetcare/appointments/from-rescue-request",
                                "/api/vetcare/appointments/from-rescue-mission/*")
                        .hasAnyRole("RESCUE_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/vetcare/appointments/*/reschedule",
                                "/api/vetcare/appointments/*/cancel")
                        .hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/vetcare/appointments")
                        .hasAnyRole("USER", "ADMIN")
                        // Every other write is reserved to administrators
                        .requestMatchers("/api/vetcare/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .build();
    }

    // Keycloak puts roles in realm_access.roles; Spring expects ROLE_xxx authorities
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>();
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            if (realmAccess != null && realmAccess.get("roles") instanceof List<?> roles) {
                roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
            }
            return authorities;
        });
        return converter;
    }
}
