package com.pawradise.animal_rescue_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;

import java.util.List;

@Schema(description = "Paramètres optionnels de déploiement complet (équipe + ressources Donation)")
public record MissionDispatchRequestDTO(
        @Schema(description = "Liste des ressources à réserver (par défaut Cage de transport x1)")
        @Valid List<MissionResourceItemRequestDTO> items,
        @Schema(description = "Note logistique pour l'équipe et Donation", example = "Urgence terrain")
        String note
) {
}
