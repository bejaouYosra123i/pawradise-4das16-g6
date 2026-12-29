package com.pawradise.animal_rescue_service.dto;

import com.pawradise.animal_rescue_service.enums.MissionOutcome;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Données de clôture d'une mission de sauvetage")
public record MissionCompleteRequestDTO(
        @Schema(description = "Issue finale de l'intervention", example = "ANIMAL_SECURED")
        @NotNull(message = "L'issue de la mission est obligatoire")
        MissionOutcome outcome,

        @Schema(description = "État de l'animal après l'intervention", example = "Animal stabilisé et pris en charge")
        String animalCondition,

        @Schema(description = "Indique si l'animal est prêt pour publication à l'adoption", example = "true")
        Boolean readyForAdoption
) {
}
