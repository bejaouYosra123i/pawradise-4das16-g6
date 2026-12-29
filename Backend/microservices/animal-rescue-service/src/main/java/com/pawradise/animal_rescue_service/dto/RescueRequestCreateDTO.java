package com.pawradise.animal_rescue_service.dto;

import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Données de création ou mise à jour d'un signalement de sauvetage")
public record RescueRequestCreateDTO(
        @Schema(description = "Identifiant de l'animal (optionnel si inconnu)", example = "10")
        Long animalId,

        @Schema(description = "Espèce de l'animal", example = "dog")
        @NotBlank(message = "Le type d'animal est obligatoire")
        String animalType,

        @Schema(description = "Nom du déclarant", example = "Hiba Ben Salah")
        @NotBlank(message = "Le nom du déclarant est obligatoire")
        String reporterName,

        @Schema(description = "Téléphone du déclarant", example = "20111222")
        String reporterPhone,

        @Schema(description = "Description de la situation et des blessures", example = "Chien blessé à la patte près du parc")
        @NotBlank(message = "La description est obligatoire")
        @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères")
        String description,

        @Schema(description = "URL de photo de l'animal (optionnelle)", example = "https://example.org/dog.jpg")
        String photoUrl,

        @Schema(description = "Adresse ou zone d'intervention", example = "Rue Ibn Khaldoun, Ariana")
        @NotBlank(message = "L'adresse est obligatoire")
        String locationAddress,

        @Schema(description = "Niveau d'urgence estimé", example = "HIGH")
        @NotNull(message = "Le niveau d'urgence est obligatoire")
        UrgencyLevel urgencyLevel
) {
}