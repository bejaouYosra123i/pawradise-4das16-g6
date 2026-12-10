package com.pawradise.vetcare.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record RescheduleRequest(@NotNull LocalDateTime dateTime) {}
