package tn.esprit.gateway.apigateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/actuator/health").permitAll()
                        .pathMatchers(HttpMethod.GET, "/lost-found/api/uploads/{filename}").permitAll()
                        .pathMatchers(HttpMethod.GET, "/lost-found/api/reports", "/lost-found/api/reports/{id:[0-9]+}", "/lost-found/api/reports/search", "/lost-found/api/lost-reports", "/lost-found/api/lost-reports/{id:[0-9]+}", "/lost-found/api/lost-reports/urgent", "/lost-found/api/found-reports", "/lost-found/api/found-reports/{id:[0-9]+}").permitAll()
                        .pathMatchers(
                                HttpMethod.GET,
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/webjars/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/marketplace/v3/api-docs",
                                "/marketplace/v3/api-docs/**",
                                "/rescue/v3/api-docs",
                                "/rescue/v3/api-docs/**",
                                "/lost-found/v3/api-docs",
                                "/lost-found/v3/api-docs/**",
                                "/vetcare/v3/api-docs",
                                "/vetcare/v3/api-docs/**",
                                "/donation/v3/api-docs",
                                "/donation/v3/api-docs/**",
                                "/adoption/v3/api-docs",
                                "/adoption/v3/api-docs/**",
                                "/adoption/swagger-ui.html",
                                "/adoption/swagger-ui/**")
                        .permitAll()
                        .pathMatchers(HttpMethod.GET,
                                "/marketplace/api/products",
                                "/marketplace/api/products/{id}",
                                "/marketplace/api/categories",
                                "/marketplace/api/categories/{id}",
                                "/rescue/api/rescue/missions",
                                "/rescue/api/rescue/missions/**")
                        .permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }
}
