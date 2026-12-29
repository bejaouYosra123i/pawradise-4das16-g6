package com.pawradise.animal_rescue_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Données de création ou mise à jour d'une mission de sauvetage")
public record RescueMissionCreateDTO(

        @Schema(description = "Identifiant du signalement associé", example = "1")
        @NotNull(message = "L'identifiant de la demande est obligatoire")
        Long requestId,

        @Schema(description = "Code unique de la mission", example = "RES-2026-001")
        @NotBlank(message = "Le code mission est obligatoire")
        String missionCode,

        @Schema(description = "État clinique observé sur l'animal", example = "Fracture patte avant droite")
        String animalCondition
) {
}