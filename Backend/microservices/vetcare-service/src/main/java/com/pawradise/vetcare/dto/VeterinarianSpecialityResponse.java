package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.VeterinarianSpeciality;

public record VeterinarianSpecialityResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Clinique Les Berges") String name,
        @Schema(example = "Small animal care") String description,
        VeterinarianResponse veterinarian,
        SpecialtyResponse specialty) {

    public static VeterinarianSpecialityResponse from(VeterinarianSpeciality v) {
        return new VeterinarianSpecialityResponse(v.getId(), v.getName(), v.getDescription(),
                VeterinarianResponse.from(v.getVeterinarian()), SpecialtyResponse.from(v.getSpecialty()));
    }
}
