package com.pawradise.animal_rescue_service.dto;

import jakarta.validation.Valid;

import java.util.List;

public record MissionDispatchRequestDTO(
        @Valid List<MissionResourceItemRequestDTO> items,
        String note
) {
}
