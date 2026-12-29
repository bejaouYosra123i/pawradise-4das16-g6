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
import io.swagger.v3.oas.annotations.Operation;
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
    @Operation(summary = "Créer une mission de sauvetage", description = "Transforme un signalement PENDING en mission PROPOSED (rôle RESCUE_SERVICE ou ADMIN).")
    @ApiResponse(responseCode = "201", description = "Mission créée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    @ApiResponse(responseCode = "409", description = "Le signalement ou le code mission est en conflit")
    public ResponseEntity<RescueMissionResponseDTO> create(
            @Valid @RequestBody RescueMissionCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @PostMapping("/{missionId}/assign-team/{teamId}")
    @Operation(summary = "Affecter manuellement une équipe", description = "Vérifie le dossier médical et vaccinal dans VetCare avant d'affecter l'équipe.")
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
    @Operation(summary = "Affectation automatique intelligente", description = "Sélectionne l'équipe optimale selon l'urgence et le risque médical VetCare.")
    @ApiResponse(responseCode = "200", description = "Équipe affectée automatiquement")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Aucune équipe disponible ou habilitée")
    @ApiResponse(responseCode = "503", description = "Service médical distant indisponible")
    public RescueAssignmentResponseDTO smartAssignTeam(@PathVariable Long missionId) {
        return service.smartAssignTeam(missionId);
    }

    @PostMapping("/{missionId}/dispatch")
    @Operation(summary = "Orchestrer le déploiement complet", description = "Affecte l'équipe après contrôle VetCare et demande les ressources à Donation dans une transaction atomique.")
    @ApiResponse(responseCode = "201", description = "Mission envoyée aux équipes")
    @ApiResponse(responseCode = "400", description = "Données de dispatch invalides")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "La mission ne peut pas être envoyée")
    @ApiResponse(responseCode = "503", description = "Service VetCare ou Donation indisponible")
    public ResponseEntity<MissionDispatchResponseDTO> dispatchMission(
            @PathVariable Long missionId,
            @Valid @RequestBody(required = false) MissionDispatchRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orchestrationService.dispatchMission(missionId, dto));
    }

    @PostMapping("/{missionId}/request-resources")
    @Operation(summary = "Demander des ressources à Donation", description = "Vérifie le stock dans Donation et soumet une demande logistique priorisée.")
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
    @Operation(summary = "Approvisionnement hybride Donation + Marketplace", description = "Utilise le stock gratuit Donation en priorité puis commande le reste sur Marketplace.")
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
    @Operation(summary = "Synchroniser les ressources avec Donation", description = "Met à jour les statuts des ressources locales selon la décision de Donation.")
    @ApiResponse(responseCode = "200", description = "Ressources synchronisées")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "503", description = "Service de ressources distant indisponible")
    public MissionLogisticsResponseDTO syncResources(@PathVariable Long missionId) {
        return resourceService.syncResourcesWithDonation(missionId);
    }

    @PostMapping("/{missionId}/start")
    @Operation(summary = "Démarrer une mission sur le terrain", description = "Passe la mission du statut ASSIGNED à ON_SITE.")
    @ApiResponse(responseCode = "200", description = "Mission démarrée")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "La mission doit être affectée avant son démarrage")
    public RescueMissionResponseDTO startMission(@PathVariable Long missionId) {
        return service.startMission(missionId);
    }

    @PostMapping("/{missionId}/complete")
    @Operation(summary = "Clôturer une mission", description = "Libère l'équipe, clôture la demande et publie les événements RabbitMQ vers VetCare et Adoption.")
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
    @Operation(summary = "Lister les missions", description = "Endpoint public permettant de lister les missions, avec filtre optionnel par statut.")
    @ApiResponse(responseCode = "200", description = "Missions trouvées")
    public List<RescueMissionResponseDTO> list(
            @RequestParam(required = false) MissionStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une mission par ID", description = "Endpoint public retournant le détail d'une mission.")
    @ApiResponse(responseCode = "200", description = "Mission trouvée")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    public RescueMissionResponseDTO get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour une mission", description = "Modifie le code mission ou la condition de l'animal (rôle RESCUE_SERVICE ou ADMIN).")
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
    @Operation(summary = "Supprimer une mission", description = "Supprime une mission qui n'est pas en cours sur le terrain (rôle RESCUE_SERVICE ou ADMIN).")
    @ApiResponse(responseCode = "204", description = "Mission supprimée")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Mission liée à des opérations en cours")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
