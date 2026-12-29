package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Specialty;

public record SpecialtyResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Surgery") String name,
        @Schema(example = "Soft-tissue surgery") String description) {

    public static SpecialtyResponse from(Specialty s) {
        return s == null ? null : new SpecialtyResponse(s.getId(), s.getName(), s.getDescription());
    }
}
