package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.VeterinaryClinic;

public record ClinicResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Clinique Les Berges") String name,
        @Schema(example = "Small animal care") String description,
        @Schema(example = "12 Rue du Lac") String address,
        @Schema(example = "Tunis") String city,
        @Schema(example = "+216 71 000 000") String phone,
        @Schema(example = "contact@example.com") String email,
        @Schema(example = "Mon-Sat 08:00-18:00") String openingHours,
        @Schema(example = "true") Boolean emergencyService) {

    public static ClinicResponse from(VeterinaryClinic c) {
        return new ClinicResponse(c.getId(), c.getName(), c.getDescription(), c.getAddress(), c.getCity(),
                c.getPhone(), c.getEmail(), c.getOpeningHours(), c.getEmergencyService());
    }
}
