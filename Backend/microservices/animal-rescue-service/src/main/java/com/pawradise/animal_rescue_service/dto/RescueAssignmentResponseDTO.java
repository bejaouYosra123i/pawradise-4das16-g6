package com.pawradise.animal_rescue_service.dto;

import com.pawradise.animal_rescue_service.client.dto.VetMedicalRecordDTO;
import com.pawradise.animal_rescue_service.client.dto.VetVaccinationStatusDTO;

public record RescueAssignmentResponseDTO(
        RescueMissionResponseDTO mission,
        RescueTeamResponseDTO assignedTeam,
        String selectionStrategy,
        String decisionReason,
        boolean vetCareChecked,
        boolean medicalRisk,
        VetMedicalRecordDTO medicalRecord,
        VetVaccinationStatusDTO vaccinationStatus
) {
}
