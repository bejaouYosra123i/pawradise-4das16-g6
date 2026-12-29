package com.pawradise.vetcare.dto;

import com.pawradise.vetcare.entities.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ConsultationUpdateRequest(
        @NotBlank @Size(max = 1000) String diagnosis,
        @NotNull Severity severity,
        @Positive Double weightKg) {}
