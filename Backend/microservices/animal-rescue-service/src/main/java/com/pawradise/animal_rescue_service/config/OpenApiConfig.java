package com.pawradise.animal_rescue_service.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Pawradise Animal Rescue API",
                version = "v1",
                description = "API de gestion des signalements, équipes, ressources et missions de sauvetage."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Jeton JWT Keycloak. Les opérations de sauvetage nécessitent le rôle RESCUE_SERVICE ou ADMIN.")
public class OpenApiConfig {

    @Bean
    OpenApiCustomizer securityErrorResponses() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().values().stream()
                    .flatMap(path -> path.readOperations().stream())
                    .forEach(operation -> {
                        operation.getResponses().addApiResponse(
                                "401", new ApiResponse().description("Jeton Bearer absent ou invalide"));
                        operation.getResponses().addApiResponse(
                                "403", new ApiResponse().description("Rôle insuffisant pour cette opération"));
                    });
        };
    }
}
