package com.pawradise.vetcare.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.pawradise.vetcare.entities.Consultation;
import com.pawradise.vetcare.entities.Severity;

public record ConsultationResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Mild ear infection") String diagnosis,
        @Schema(example = "MILD") Severity severity,
        @Schema(example = "12.5") Double weightKg,
        AppointmentResponse appointment,
        MedicalRecordResponse medicalRecord) {

    public static ConsultationResponse from(Consultation c) {
        return new ConsultationResponse(c.getId(), c.getDiagnosis(), c.getSeverity(), c.getWeightKg(),
                AppointmentResponse.from(c.getAppointment()), MedicalRecordResponse.from(c.getMedicalRecord()));
    }
}
