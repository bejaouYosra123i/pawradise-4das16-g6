package com.pawradise.animal_rescue_service.dto;

import com.pawradise.animal_rescue_service.enums.MissionOutcome;
import jakarta.validation.constraints.NotNull;

public record MissionCompleteRequestDTO(
        @NotNull(message = "L'issue de la mission est obligatoire")
        MissionOutcome outcome,

        String animalCondition,

        Boolean readyForAdoption
) {
}
