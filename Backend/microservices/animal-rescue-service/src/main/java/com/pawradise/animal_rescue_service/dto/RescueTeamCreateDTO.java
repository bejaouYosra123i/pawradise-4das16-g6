package com.pawradise.animal_rescue_service.dto;

import com.pawradise.animal_rescue_service.enums.TeamType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Données de création ou mise à jour d'une équipe de sauvetage")
public record RescueTeamCreateDTO(

        @Schema(description = "Nom de l'équipe", example = "Clinique Urgence Ariana")
        @NotBlank(message = "Le nom de l'équipe est obligatoire")
        String name,

        @Schema(description = "Type d'équipe", example = "VET")
        @NotNull(message = "Le type d'équipe est obligatoire")
        TeamType type,

        @Schema(description = "Description des compétences et équipements", example = "Équipe vétérinaire mobile 24/7")
        String description,

        @Schema(description = "Zone géographique de base", example = "Ariana")
        @NotBlank(message = "La zone de base est obligatoire")
        String baseZone,

        @Schema(description = "Note de qualité entre 0.0 et 5.0", example = "4.8")
        @DecimalMin(value = "0.0", message = "La note doit être >= 0.0")
        @DecimalMax(value = "5.0", message = "La note doit être <= 5.0")
        Double rating
) {
}