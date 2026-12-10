package com.pawradise.animal_rescue_service.messaging.event;

import com.pawradise.animal_rescue_service.enums.MissionOutcome;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;

import java.time.LocalDateTime;

public record RescueMissionCompletedEvent(
        Long missionId,
        String missionCode,
        Long requestId,
        Long animalId,
        String animalType,
        Long teamId,
        MissionOutcome outcome,
        String animalCondition,
        Boolean readyForAdoption,
        UrgencyLevel urgencyLevel,
        LocalDateTime completedAt
) {
}
