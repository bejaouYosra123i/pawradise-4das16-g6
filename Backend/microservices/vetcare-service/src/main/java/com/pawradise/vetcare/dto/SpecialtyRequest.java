package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record SpecialtyRequest(
        @Schema(example = "Clinique Les Berges") @NotBlank String name,
        @Schema(example = "Small animal care") String description) {
}
