package tn.esprit.marketplace.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Payload to create or update a product category")
public record CategoryRequest(
        @Schema(description = "Category name", example = "Nutrition")
        @NotBlank String name,
        @Schema(description = "Optional category description", example = "Dry food, wet food, and treats")
        String description) {
}
