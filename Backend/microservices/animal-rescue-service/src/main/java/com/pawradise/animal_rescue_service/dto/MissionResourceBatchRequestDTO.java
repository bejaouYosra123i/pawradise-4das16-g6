package com.pawradise.animal_rescue_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record MissionResourceBatchRequestDTO(
        @NotEmpty(message = "Au moins une ressource est requise")
        @Valid
        List<MissionResourceItemRequestDTO> items,

        String note
) {
}
