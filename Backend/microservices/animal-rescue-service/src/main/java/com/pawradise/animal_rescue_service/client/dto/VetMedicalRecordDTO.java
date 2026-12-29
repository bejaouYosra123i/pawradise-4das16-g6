package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VetMedicalRecordDTO(
        Long id,
        Long animalId,
        String bloodType,
        String allergies,
        String chronicConditions,
        LocalDateTime createdAt,
        LocalDateTime lastUpdated
) {
}
