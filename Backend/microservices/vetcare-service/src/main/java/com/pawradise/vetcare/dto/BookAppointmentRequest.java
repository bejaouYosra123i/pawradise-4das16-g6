package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record BookAppointmentRequest(
        @Schema(example = "101") @NotNull Long animalId,
        @Schema(example = "5") Long ownerId,
        @Schema(example = "2027-01-15T10:00:00") @NotNull @Future LocalDateTime dateTime,
        @Schema(example = "Annual check-up") @NotBlank String reason,
        @Schema(example = "1") Long veterinarianId) {}
