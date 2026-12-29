package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import com.pawradise.vetcare.entities.VeterinarianStatus;

public record VeterinarianRequest(
        @Schema(example = "Sami") @NotBlank String firstName,
        @Schema(example = "Ben Ali") @NotBlank String lastName,
        @Schema(example = "VET-2026-001") @NotBlank String licenseNumber,
        @Schema(example = "+216 71 000 000") String phone,
        @Schema(example = "contact@example.com") String email,
        @Schema(example = "12") Long userId,
        @Schema(example = "ACTIVE") VeterinarianStatus status,
        @NotNull @Valid Ref clinic) {
}
