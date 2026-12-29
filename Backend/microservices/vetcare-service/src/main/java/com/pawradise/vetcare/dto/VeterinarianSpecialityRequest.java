package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;

public record VeterinarianSpecialityRequest(
        @Schema(example = "Clinique Les Berges") String name,
        @Schema(example = "Small animal care") String description,
        @NotNull @Valid Ref veterinarian,
        @NotNull @Valid Ref specialty) {
}
