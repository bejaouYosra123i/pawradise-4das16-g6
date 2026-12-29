package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Specialty;

public record SpecialtyResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Clinique Les Berges") String name,
        @Schema(example = "Small animal care") String description) {

    public static SpecialtyResponse from(Specialty s) {
        return s == null ? null : new SpecialtyResponse(s.getId(), s.getName(), s.getDescription());
    }
}
