package com.pawradise.lostandfoundservice.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger documentation for the Lost &amp; Found service.
 * The "/lost-found" server prefix lets "Try it out" call the service through the API Gateway.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Pawradise - Lost & Found API",
                version = "1.0",
                description = "Gestion des signalements d'animaux perdus et trouvés, indices, correspondances, "
                        + "réclamations de propriété et transferts vers l'adoption ou le sauvetage."),
        servers = @Server(url = "/lost-found", description = "Via l'API Gateway (prefixe /lost-found)"),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Jeton JWT Keycloak (rôle USER ou ADMIN ; la suppression des signalements "
                + "lost/found nécessite le rôle ADMIN).")
public class OpenApiConfig {
}
