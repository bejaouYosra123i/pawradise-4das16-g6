package com.pawradise.animal_rescue_service.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RescueReferralRequestedEvent(
        Long reportId,
        Long animalId,
        String animalType,
        String breed,
        String color,
        String description,
        String photoUrl,
        String city,
        String locationAddress,
        String reporterName,
        String reporterPhone,
        Boolean injured,
        LocalDateTime requestedAt
) {
}
