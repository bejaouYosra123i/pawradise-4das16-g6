package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import java.time.LocalDateTime;

public record AppointmentResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "2027-01-15T10:00:00") LocalDateTime dateTime,
        @Schema(example = "Annual check-up") String reason,
        @Schema(example = "SCHEDULED") AppointmentStatus status,
        @Schema(example = "101") Long animalId,
        @Schema(example = "5") Long ownerId,
        @Schema(example = "7") Long rescueMissionId,
        VeterinarianResponse veterinarian) {

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(a.getId(), a.getDateTime(), a.getReason(), a.getStatus(), a.getAnimalId(),
                a.getOwnerId(), a.getRescueMissionId(), VeterinarianResponse.from(a.getVeterinarian()));
    }
}
