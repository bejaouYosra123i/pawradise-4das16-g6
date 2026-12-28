package com.pawradise.vetcare.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record BookAppointmentRequest(
        @NotNull Long animalId,
        Long ownerId,
        @NotNull @Future LocalDateTime dateTime,
        @NotBlank String reason,
        Long veterinarianId) {}
