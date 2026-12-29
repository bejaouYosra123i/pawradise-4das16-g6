package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record SpecialtyRequest(
        @Schema(example = "Surgery") @NotBlank String name,
        @Schema(example = "Soft-tissue surgery") String description) {
}
