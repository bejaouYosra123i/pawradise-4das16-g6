package com.pawradise.animal_rescue_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

@Schema(description = "Demande d'approvisionnement hybride Donation + Marketplace")
public record HybridProcurementRequestDTO(
        @Schema(description = "Articles requis pour la mission")
        @NotEmpty(message = "Au moins une ressource est requise")
        @Valid
        List<MissionResourceItemRequestDTO> items,

        @Schema(description = "Méthode de paiement Marketplace si repli nécessaire", example = "CASH_ON_DELIVERY")
        String paymentMethod,

        @Schema(description = "Note logistique complémentaire", example = "Approvisionnement mission critique")
        String note
) {
}
