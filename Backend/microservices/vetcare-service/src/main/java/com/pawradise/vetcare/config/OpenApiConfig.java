package com.pawradise.vetcare.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Pawradise VetCare API", version = "v1",
                description = "Clinics, veterinarians, appointments, medical records and vaccinations."),
        servers = @Server(url = "/vetcare", description = "Through the API Gateway"),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Keycloak JWT. Administrative writes require the ADMIN role.")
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
                                "401", new ApiResponse().description("Missing or invalid token"));
                        operation.getResponses().addApiResponse(
                                "403", new ApiResponse().description("Insufficient role"));
                    });
        };
    }
}
