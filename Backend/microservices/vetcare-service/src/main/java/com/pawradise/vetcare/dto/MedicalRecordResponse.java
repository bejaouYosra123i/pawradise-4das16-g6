package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.MedicalRecord;
import java.time.LocalDateTime;

public record MedicalRecordResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "101") Long animalId,
        @Schema(example = "DEA 1.1+") String bloodType,
        @Schema(example = "Penicillin") String allergies,
        @Schema(example = "None") String chronicConditions,
        @Schema(example = "2026-12-28T20:26:04") LocalDateTime createdAt,
        @Schema(example = "2026-12-28T20:26:04") LocalDateTime lastUpdated) {

    public static MedicalRecordResponse from(MedicalRecord m) {
        return new MedicalRecordResponse(m.getId(), m.getAnimalId(), m.getBloodType(), m.getAllergies(),
                m.getChronicConditions(), m.getCreatedAt(), m.getLastUpdated());
    }
}
