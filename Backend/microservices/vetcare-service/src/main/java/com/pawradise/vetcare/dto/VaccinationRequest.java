package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record VaccinationRequest(
        @Schema(example = "101") @NotNull Long animalId,
        @Schema(example = "Rabies") @NotBlank String vaccineName,
        @Schema(example = "Core") String vaccineType,
        @Schema(example = "RB-4821") String batchNumber,
        @Schema(example = "2026-12-01") @NotNull LocalDate administeredAt,
        @Schema(example = "2027-12-01") LocalDate nextDueDate) {}
