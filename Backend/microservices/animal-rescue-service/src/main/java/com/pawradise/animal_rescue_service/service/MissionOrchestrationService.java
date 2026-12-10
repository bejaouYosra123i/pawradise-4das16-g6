package com.pawradise.animal_rescue_service.service;

import com.pawradise.animal_rescue_service.dto.MissionDispatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionDispatchResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionLogisticsResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceBatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceItemRequestDTO;
import com.pawradise.animal_rescue_service.dto.RescueAssignmentResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MissionOrchestrationService {

    private static final String DEFAULT_SAFETY_ITEM = "Cage de transport";

    private final RescueMissionService missionService;
    private final ResourceRequirementService resourceService;

    /**
     * Fonctionnalité synchrone multi-microservices #1 (Animal Rescue -> VetCare + Donation) :
     * 1) Vérifie le profil médical/vaccinal dans VetCare et sélectionne l'équipe optimale.
     * 2) Déduit ou vérifie le kit matériel requis dans Donation selon le risque médical.
     * 3) Garantit l'atomicité : si Donation échoue (stock/absence/panne), l'affectation est annulée (rollback).
     */
    @Transactional
    public MissionDispatchResponseDTO dispatchMission(Long missionId, MissionDispatchRequestDTO dto) {
        RescueAssignmentResponseDTO assignment = missionService.smartAssignTeam(missionId);

        List<MissionResourceItemRequestDTO> itemsToRequest =
                (dto != null && dto.items() != null && !dto.items().isEmpty())
                        ? dto.items()
                        : List.of(new MissionResourceItemRequestDTO(DEFAULT_SAFETY_ITEM, 1));

        String enrichedNote = buildDispatchNote(dto != null ? dto.note() : null, assignment);
        MissionResourceBatchRequestDTO batch = new MissionResourceBatchRequestDTO(itemsToRequest, enrichedNote);

        MissionLogisticsResponseDTO logistics = resourceService.requestResourcesForMission(missionId, batch);

        String summary = String.format(
                "Déploiement complet validé pour %s : équipe '%s' (%s) + demande Donation #%s (priorité=%s)",
                assignment.mission().missionCode(),
                assignment.assignedTeam().name(),
                assignment.selectionStrategy(),
                logistics.donationRequestId(),
                logistics.computedPriority());

        return new MissionDispatchResponseDTO(assignment, logistics, summary);
    }

    private String buildDispatchNote(String customNote, RescueAssignmentResponseDTO assignment) {
        StringBuilder sb = new StringBuilder();
        if (customNote != null && !customNote.isBlank()) {
            sb.append(customNote.trim()).append(" | ");
        }
        sb.append("Protocole VetCare (stratégie=").append(assignment.selectionStrategy())
                .append(", risqueMédical=").append(assignment.medicalRisk()).append(")");
        return sb.toString();
    }
}
