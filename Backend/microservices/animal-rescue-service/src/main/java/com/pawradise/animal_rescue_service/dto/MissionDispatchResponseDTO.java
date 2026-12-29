package com.pawradise.animal_rescue_service.dto;

public record MissionDispatchResponseDTO(
        RescueAssignmentResponseDTO assignment,
        MissionLogisticsResponseDTO logistics,
        String dispatchSummary
) {
}
