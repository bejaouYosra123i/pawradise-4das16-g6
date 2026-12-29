package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

public record ClinicRequest(
        @Schema(example = "Clinique Les Berges") @NotBlank String name,
        @Schema(example = "Small animal care") String description,
        @Schema(example = "12 Rue du Lac") String address,
        @Schema(example = "Tunis") String city,
        @Schema(example = "+216 71 000 000") String phone,
        @Schema(example = "contact@example.com") String email,
        @Schema(example = "Mon-Sat 08:00-18:00") String openingHours,
        @Schema(example = "true") Boolean emergencyService) {
}
