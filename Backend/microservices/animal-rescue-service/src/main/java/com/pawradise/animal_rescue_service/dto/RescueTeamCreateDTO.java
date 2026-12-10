package com.pawradise.animal_rescue_service.dto;

import com.pawradise.animal_rescue_service.enums.TeamType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RescueTeamCreateDTO(

        @NotBlank(message = "Le nom de l'équipe est obligatoire")
        String name,

        @NotNull(message = "Le type d'équipe est obligatoire")
        TeamType type,

        String description,

        @NotBlank(message = "La zone de base est obligatoire")
        String baseZone,

        @DecimalMin(value = "0.0", message = "La note doit être >= 0.0")
        @DecimalMax(value = "5.0", message = "La note doit être <= 5.0")
        Double rating
) {
}