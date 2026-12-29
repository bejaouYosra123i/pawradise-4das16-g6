package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;

public record Ref(
        @Schema(example = "1") @NotNull Long id) {
}
