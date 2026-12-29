
package tn.esprit.marketplace.config;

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
import jakarta.servlet.DispatcherType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth
                                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/prometheus").permitAll()

                        // Documentation OpenAPI / Swagger UI
                        .requestMatchers(HttpMethod.GET,
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**"
                        ).permitAll()

                        // Catalogue public
                        .requestMatchers(HttpMethod.GET,
                                "/api/products",
                                "/api/products/{id}",
                                "/api/categories",
                                "/api/categories/{id}"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/sellers")
                        .hasAnyRole("BUYER", "SELLER")

                        .requestMatchers(HttpMethod.GET, "/api/sellers")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.PUT,
                                "/api/sellers/*/activate",
                                "/api/sellers/*/suspend")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.DELETE, "/api/sellers/*")
                        .hasRole("ADMIN")

                        .requestMatchers("/api/sellers/**")
                        .hasAnyRole("BUYER", "SELLER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/products")
                        .hasRole("SELLER")

                        .requestMatchers(HttpMethod.PUT, "/api/products/*")
                        .hasRole("SELLER")

                        .requestMatchers(HttpMethod.DELETE, "/api/products/*")
                        .hasRole("SELLER")
                                // Panier
                                .requestMatchers("/api/cart/**")
                                .hasAnyRole("BUYER", "SELLER")

// Commandes personnelles
                                .requestMatchers(HttpMethod.GET,
                                        "/api/orders/{id}",
                                        "/api/orders/user/{userId}")
                                .hasAnyRole("BUYER", "SELLER")

                                .requestMatchers(HttpMethod.PUT,
                                        "/api/orders/{id}/cancel")
                                .hasAnyRole("BUYER", "SELLER")
                                // Paiements
                                .requestMatchers(HttpMethod.POST,
                                        "/api/payments/orders/*/pay")
                                .hasAnyRole("BUYER", "SELLER")

                                .requestMatchers(HttpMethod.GET,
                                        "/api/payments/orders/*")
                                .hasAnyRole("BUYER", "SELLER", "ADMIN")

// Livraisons
                                .requestMatchers(HttpMethod.GET,
                                        "/api/deliveries/**")
                                .hasAnyRole("BUYER", "SELLER", "ADMIN")

                                .requestMatchers(HttpMethod.PUT,
                                        "/api/deliveries/orders/*/status")
                                .hasRole("ADMIN")
                                // Commandes directes et Animal Rescue
                                .requestMatchers(HttpMethod.POST, "/api/orders")
                                .hasAnyRole("BUYER", "SELLER", "RESCUE_SERVICE")

// Rapport des campagnes Donation
                                .requestMatchers(HttpMethod.GET,
                                        "/api/orders/campaign/*")
                                .hasAnyRole("DONATION_SERVICE", "ADMIN")
                                // Coupons
                                .requestMatchers(HttpMethod.GET, "/api/coupons")
                                .hasRole("ADMIN")

                                .requestMatchers(HttpMethod.GET, "/api/coupons/user/*")
                                .hasAnyRole("BUYER", "SELLER")
                                // Kit de bienvenue
                                .requestMatchers(HttpMethod.POST,
                                        "/api/orders/adoption-kit")
                                .hasAnyRole("BUYER", "SELLER")

// Commandes financees
                                .requestMatchers(HttpMethod.POST,
                                        "/api/orders/campaign",
                                        "/api/orders/rescue-supplies")
                                .hasRole("ADMIN")

// Recommandations
                                .requestMatchers(HttpMethod.GET,
                                        "/api/products/recommendations/*")
                                .hasAnyRole("BUYER", "SELLER", "ADMIN")
                                // Ventes personnelles du vendeur
                                .requestMatchers(HttpMethod.GET,
                                        "/api/orders/seller/*")
                                .hasRole("SELLER")

                        // Administration des categories
                        .requestMatchers("/api/categories/**")
                        .hasRole("ADMIN")

                        // Routes restantes : protection provisoire
                        .anyRequest().denyAll()
                )

                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(jwtAuthConverter())));

        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthConverter() {

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {

            Collection<GrantedAuthority> authorities =
                    new ArrayList<>();

            Map<String, Object> realmAccess =
                    jwt.getClaimAsMap("realm_access");

            if (realmAccess != null &&
                    realmAccess.get("roles") instanceof Collection<?> roles) {

                for (Object role : roles) {
                    authorities.add(
                            new SimpleGrantedAuthority("ROLE_" + role)
                    );
                }
            }

            return authorities;
        });

        return converter;
    }
}
