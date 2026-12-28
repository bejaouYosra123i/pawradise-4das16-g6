package com.pawradise.animal_rescue_service.controller;

import com.pawradise.animal_rescue_service.dto.HybridProcurementRequestDTO;
import com.pawradise.animal_rescue_service.dto.HybridProcurementResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionCompleteRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionCompleteResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionDispatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionDispatchResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionLogisticsResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceBatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.RescueAssignmentResponseDTO;
import com.pawradise.animal_rescue_service.dto.RescueMissionCreateDTO;
import com.pawradise.animal_rescue_service.dto.RescueMissionResponseDTO;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.service.MissionOrchestrationService;
import com.pawradise.animal_rescue_service.service.RescueMissionService;
import com.pawradise.animal_rescue_service.service.ResourceRequirementService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rescue/missions")
@RequiredArgsConstructor
@Tag(name = "Rescue missions", description = "Affectation et cycle de vie des missions de sauvetage")
public class RescueMissionController {

    private final RescueMissionService service;
    private final ResourceRequirementService resourceService;
    private final MissionOrchestrationService orchestrationService;

    @PostMapping
    @ApiResponse(responseCode = "201", description = "Mission créée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    @ApiResponse(responseCode = "409", description = "Le signalement ne peut pas être transformé en mission")
    public ResponseEntity<RescueMissionResponseDTO> create(
            @Valid @RequestBody RescueMissionCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @PostMapping("/{missionId}/assign-team/{teamId}")
    @ApiResponse(responseCode = "200", description = "Équipe affectée après contrôle VetCare")
    @ApiResponse(responseCode = "404", description = "Mission ou équipe introuvable")
    @ApiResponse(responseCode = "409", description = "Mission ou équipe incompatible avec l'affectation")
    @ApiResponse(responseCode = "503", description = "Service médical distant indisponible")
    public RescueAssignmentResponseDTO assignTeam(
            @PathVariable Long missionId,
            @PathVariable Long teamId) {
        return service.assignTeam(missionId, teamId);
    }

    @PostMapping("/{missionId}/smart-assign")
    @ApiResponse(responseCode = "200", description = "Équipe affectée automatiquement")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Aucune équipe disponible ou habilitée")
    @ApiResponse(responseCode = "503", description = "Service médical distant indisponible")
    public RescueAssignmentResponseDTO smartAssignTeam(@PathVariable Long missionId) {
        return service.smartAssignTeam(missionId);
    }

    @PostMapping("/{missionId}/dispatch")
    @ApiResponse(responseCode = "201", description = "Mission envoyée aux équipes")
    @ApiResponse(responseCode = "400", description = "Données de dispatch invalides")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "La mission ne peut pas être envoyée")
    public ResponseEntity<MissionDispatchResponseDTO> dispatchMission(
            @PathVariable Long missionId,
            @Valid @RequestBody(required = false) MissionDispatchRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orchestrationService.dispatchMission(missionId, dto));
    }

    @PostMapping("/{missionId}/request-resources")
    @ApiResponse(responseCode = "201", description = "Demande de ressources créée")
    @ApiResponse(responseCode = "400", description = "Données de demande invalides")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Demande incompatible avec l'état de la mission")
    @ApiResponse(responseCode = "503", description = "Service de ressources distant indisponible")
    public ResponseEntity<MissionLogisticsResponseDTO> requestResources(
            @PathVariable Long missionId,
            @Valid @RequestBody(required = false) MissionResourceBatchRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resourceService.requestResourcesForMission(missionId, dto));
    }

    @PostMapping("/{missionId}/procure-resources")
    @ApiResponse(responseCode = "201", description = "Approvisionnement hybride créé")
    @ApiResponse(responseCode = "400", description = "Données d'approvisionnement invalides")
    @ApiResponse(responseCode = "404", description = "Mission ou ressource introuvable")
    @ApiResponse(responseCode = "409", description = "Approvisionnement incompatible avec l'état de la mission")
    @ApiResponse(responseCode = "503", description = "Service externe indisponible")
    public ResponseEntity<HybridProcurementResponseDTO> procureResourcesHybrid(
            @PathVariable Long missionId,
            @Valid @RequestBody HybridProcurementRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resourceService.procureResourcesHybrid(missionId, dto));
    }

    @PostMapping("/{missionId}/sync-resources")
    @ApiResponse(responseCode = "200", description = "Ressources synchronisées")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "503", description = "Service de ressources distant indisponible")
    public MissionLogisticsResponseDTO syncResources(@PathVariable Long missionId) {
        return resourceService.syncResourcesWithDonation(missionId);
    }

    @PostMapping("/{missionId}/start")
    @ApiResponse(responseCode = "200", description = "Mission démarrée")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "La mission doit être affectée avant son démarrage")
    public RescueMissionResponseDTO startMission(@PathVariable Long missionId) {
        return service.startMission(missionId);
    }

    @PostMapping("/{missionId}/complete")
    @ApiResponse(responseCode = "200", description = "Mission clôturée")
    @ApiResponse(responseCode = "400", description = "Données de clôture invalides")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "La mission ne peut pas être clôturée dans son état actuel")
    public MissionCompleteResponseDTO completeMission(
            @PathVariable Long missionId,
            @Valid @RequestBody MissionCompleteRequestDTO dto) {
        return service.completeMission(missionId, dto);
    }

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Missions trouvées")
    public List<RescueMissionResponseDTO> list(
            @RequestParam(required = false) MissionStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "Mission trouvée")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    public RescueMissionResponseDTO get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "Mission mise à jour")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public RescueMissionResponseDTO update(
            @PathVariable Long id, @Valid @RequestBody RescueMissionCreateDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Mission supprimée")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Mission liée à des opérations en cours")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
