package tn.esprit.adoption.config;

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
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Consultation des annonces : accessible aux utilisateurs authentifiés
                        .requestMatchers(HttpMethod.GET, "/api/annonces/**", "/api/candidatures/**")
                        .hasAnyRole("USER", "ADOPTION_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/annonces/*/candidatures").hasAnyRole("USER", "ADOPTION_SERVICE", "ADMIN")
                        // Création/modification d'annonces : réservé au service Adoption ou admin
                        .requestMatchers(HttpMethod.POST, "/api/annonces/**")
                        .hasAnyRole("ADOPTION_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/annonces/**")
                        .hasAnyRole("ADOPTION_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/annonces/**")
                        .hasAnyRole("ADOPTION_SERVICE", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/annonces/**")
                        .hasAnyRole("ADOPTION_SERVICE", "ADMIN")
                        // Candidatures : un utilisateur peut postuler, seul l'admin/service peut changer le statut
                        .requestMatchers(HttpMethod.POST, "/api/candidatures").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/candidatures/*/statut").hasAnyRole("ADOPTION_SERVICE", "ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .build();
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
}