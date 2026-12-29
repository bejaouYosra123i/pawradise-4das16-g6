package com.pawradise.animal_rescue_service.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VetVaccinationDTO(
        Long id,
        Long animalId,
        String vaccineName,
        String vaccineType,
        String batchNumber,
        LocalDate administeredAt,
        LocalDate nextDueDate
) {
}
