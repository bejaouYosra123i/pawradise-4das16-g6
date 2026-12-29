package com.pawradise.animal_rescue_service.messaging.event;

import java.time.LocalDateTime;

public record AnimalReadyForAdoptionEvent(
        Long missionId,
        String missionCode,
        Long animalId,
        String animalType,
        String refugeZone,
        String animalCondition,
        LocalDateTime readySince
) {
}
