package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;

public record VeterinarianSpecialityRequest(
        @Schema(example = "Surgery") String name,
        @Schema(example = "Soft-tissue surgery") String description,
        @NotNull @Valid Ref veterinarian,
        @NotNull @Valid Ref specialty) {
}
