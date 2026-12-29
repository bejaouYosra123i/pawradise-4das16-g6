package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Size;

public record MedicalRecordUpdateRequest(
        @Schema(example = "DEA 1.1+") @Size(max = 20) String bloodType,
        @Schema(example = "Penicillin") @Size(max = 1000) String allergies,
        @Schema(example = "None") @Size(max = 1000) String chronicConditions) {}
