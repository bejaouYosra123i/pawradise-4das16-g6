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
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rescue/missions")
@RequiredArgsConstructor
public class RescueMissionController {

    private final RescueMissionService service;
    private final ResourceRequirementService resourceService;
    private final MissionOrchestrationService orchestrationService;

    @PostMapping
    public ResponseEntity<RescueMissionResponseDTO> create(
            @Valid @RequestBody RescueMissionCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @PostMapping("/{missionId}/assign-team/{teamId}")
    public RescueAssignmentResponseDTO assignTeam(
            @PathVariable Long missionId,
            @PathVariable Long teamId) {
        return service.assignTeam(missionId, teamId);
    }

    @PostMapping("/{missionId}/smart-assign")
    public RescueAssignmentResponseDTO smartAssignTeam(@PathVariable Long missionId) {
        return service.smartAssignTeam(missionId);
    }

    @PostMapping("/{missionId}/dispatch")
    public ResponseEntity<MissionDispatchResponseDTO> dispatchMission(
            @PathVariable Long missionId,
            @Valid @RequestBody(required = false) MissionDispatchRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orchestrationService.dispatchMission(missionId, dto));
    }

    @PostMapping("/{missionId}/request-resources")
    public ResponseEntity<MissionLogisticsResponseDTO> requestResources(
            @PathVariable Long missionId,
            @Valid @RequestBody(required = false) MissionResourceBatchRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resourceService.requestResourcesForMission(missionId, dto));
    }

    @PostMapping("/{missionId}/procure-resources")
    public ResponseEntity<HybridProcurementResponseDTO> procureResourcesHybrid(
            @PathVariable Long missionId,
            @Valid @RequestBody HybridProcurementRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resourceService.procureResourcesHybrid(missionId, dto));
    }

    @PostMapping("/{missionId}/sync-resources")
    public MissionLogisticsResponseDTO syncResources(@PathVariable Long missionId) {
        return resourceService.syncResourcesWithDonation(missionId);
    }

    @PostMapping("/{missionId}/start")
    public RescueMissionResponseDTO startMission(@PathVariable Long missionId) {
        return service.startMission(missionId);
    }

    @PostMapping("/{missionId}/complete")
    public MissionCompleteResponseDTO completeMission(
            @PathVariable Long missionId,
            @Valid @RequestBody MissionCompleteRequestDTO dto) {
        return service.completeMission(missionId, dto);
    }

    @GetMapping
    public List<RescueMissionResponseDTO> list(
            @RequestParam(required = false) MissionStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    public RescueMissionResponseDTO get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public RescueMissionResponseDTO update(
            @PathVariable Long id, @Valid @RequestBody RescueMissionCreateDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
