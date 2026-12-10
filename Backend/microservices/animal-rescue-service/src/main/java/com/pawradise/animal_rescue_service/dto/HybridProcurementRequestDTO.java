package com.pawradise.animal_rescue_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record HybridProcurementRequestDTO(
        @NotEmpty(message = "Au moins une ressource est requise")
        @Valid
        List<MissionResourceItemRequestDTO> items,

        String paymentMethod,

        String note
) {
}
