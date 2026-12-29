package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.entities.VeterinarianStatus;

public record VeterinarianResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Sami") String firstName,
        @Schema(example = "Ben Ali") String lastName,
        @Schema(example = "VET-2026-001") String licenseNumber,
        @Schema(example = "+216 71 000 000") String phone,
        @Schema(example = "contact@example.com") String email,
        @Schema(example = "12") Long userId,
        @Schema(example = "ACTIVE") VeterinarianStatus status,
        ClinicResponse clinic) {

    public static VeterinarianResponse from(Veterinarian v) {
        if (v == null) {
            return null;
        }
        return new VeterinarianResponse(v.getId(), v.getFirstName(), v.getLastName(), v.getLicenseNumber(),
                v.getPhone(), v.getEmail(), v.getUserId(), v.getStatus(),
                v.getClinic() == null ? null : ClinicResponse.from(v.getClinic()));
    }
}
