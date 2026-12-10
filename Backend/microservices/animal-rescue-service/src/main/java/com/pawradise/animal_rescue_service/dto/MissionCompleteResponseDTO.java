package com.pawradise.animal_rescue_service.dto;

public record MissionCompleteResponseDTO(
        RescueMissionResponseDTO mission,
        boolean missionCompletedEventPublished,
        boolean adoptionEventPublished,
        String eventSummary
) {
}
