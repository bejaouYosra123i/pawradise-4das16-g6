package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record AppointmentRequest(
        @Schema(example = "1") @NotNull Long rescueRequestId,
        @Schema(example = "5") Long ownerId,
        @Schema(example = "2027-01-15T10:00:00") LocalDateTime dateTime,
        @Schema(example = "Annual check-up") String reason) {}
