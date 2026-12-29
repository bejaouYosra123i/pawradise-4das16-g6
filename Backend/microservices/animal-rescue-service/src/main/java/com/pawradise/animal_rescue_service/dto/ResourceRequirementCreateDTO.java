package com.pawradise.animal_rescue_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Besoin matériel rattaché à une mission de sauvetage")
public record ResourceRequirementCreateDTO(

        @Schema(description = "Identifiant de la mission", example = "1")
        @NotNull(message = "L'identifiant de la mission est obligatoire")
        Long missionId,

        @Schema(description = "Nom de la ressource nécessaire", example = "Cage de transport")
        @NotBlank(message = "Le nom de la ressource est obligatoire")
        String itemName,

        @Schema(description = "Quantité requise", example = "2", minimum = "1")
        @NotNull(message = "La quantité est obligatoire")
        @Min(value = 1, message = "La quantité doit être au moins 1")
        Integer quantity
) {
}