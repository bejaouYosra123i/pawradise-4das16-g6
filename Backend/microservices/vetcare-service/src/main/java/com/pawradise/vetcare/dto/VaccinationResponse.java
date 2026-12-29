package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Vaccination;
import java.time.LocalDate;

public record VaccinationResponse(
        @Schema(example = "1") Long id, @Schema(example = "101") Long animalId, @Schema(example = "Rabies") String vaccineName, @Schema(example = "Core") String vaccineType,
        @Schema(example = "RB-4821") String batchNumber, @Schema(example = "2026-12-01") LocalDate administeredAt, @Schema(example = "2027-12-01") LocalDate nextDueDate) {

    public static VaccinationResponse from(Vaccination v) {
        return new VaccinationResponse(v.getId(), v.getMedicalRecord().getAnimalId(),
                v.getVaccineName(), v.getVaccineType(), v.getBatchNumber(),
                v.getAdministeredAt(), v.getNextDueDate());
    }
}
