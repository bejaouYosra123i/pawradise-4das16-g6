package com.pawradise.vetcare.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record AppointmentRequest(
        @NotNull Long rescueRequestId,
        Long ownerId,
        LocalDateTime dateTime,
        String reason) {}
