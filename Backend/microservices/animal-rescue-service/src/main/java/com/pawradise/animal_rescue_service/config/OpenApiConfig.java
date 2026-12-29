package com.pawradise.animal_rescue_service.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Pawradise Animal Rescue API",
                version = "v1",
                description = "API de gestion des signalements, équipes, ressources et missions de sauvetage."),
        servers = {
                @Server(url = "/rescue", description = "Via l'API Gateway (préfixe /rescue)"),
                @Server(url = "/", description = "Accès direct au microservice")
        },
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Jeton JWT Keycloak. Lecture publique des missions ; création de signalement avec USER, RESCUE_SERVICE ou ADMIN ; gestion réservée à RESCUE_SERVICE ou ADMIN.")
public class OpenApiConfig {

    @Bean
    OpenApiCustomizer securityErrorResponses() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, pathItem) -> {
                boolean isPublicMissionRead = "/api/rescue/missions".equals(path)
                        || "/api/rescue/missions/{id}".equals(path);
                if (isPublicMissionRead && pathItem.getGet() != null) {
                    pathItem.getGet().setSecurity(List.of());
                }
                pathItem.readOperationsMap().forEach((method, operation) -> {
                    if (isPublicMissionRead && method == PathItem.HttpMethod.GET) {
                        return;
                    }
                    operation.getResponses().addApiResponse(
                            "401", new ApiResponse().description("Jeton Bearer absent ou invalide"));
                    operation.getResponses().addApiResponse(
                            "403", new ApiResponse().description("Rôle insuffisant pour cette opération"));
                });
            });
        };
    }
}
