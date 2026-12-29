package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record RescheduleRequest(@Schema(example = "2027-01-15T10:00:00") @NotNull LocalDateTime dateTime) {}
