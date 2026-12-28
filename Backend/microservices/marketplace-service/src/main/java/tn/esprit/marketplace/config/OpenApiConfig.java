package tn.esprit.marketplace.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI marketplaceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PAWRADISE - Marketplace Service API")
                        .version("1.0.0")
                        .description("REST API for the PAWRADISE Marketplace microservice: public catalog, "
                                + "buyer cart/orders/payments/deliveries/coupons, seller shop & stock management, "
                                + "admin moderation, and inter-service endpoints. "
                                + "Protected endpoints require a Keycloak Bearer JWT (realm: pawradise) "
                                + "with the appropriate realm role (BUYER, SELLER, ADMIN, RESCUE_SERVICE, or DONATION_SERVICE).")
                        .contact(new Contact().name("PAWRADISE - 4DAS16 Group 6")))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .name(BEARER_AUTH)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Keycloak access token issued by http://localhost:8180/realms/pawradise")));
    }
}
