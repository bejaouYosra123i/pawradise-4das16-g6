package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ConsultationUpdateRequest(
        @Schema(example = "Mild ear infection") @NotBlank @Size(max = 1000) String diagnosis,
        @Schema(example = "MILD") @NotNull Severity severity,
        @Schema(example = "12.5") @Positive Double weightKg) {}
