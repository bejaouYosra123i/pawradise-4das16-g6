package com.pawradise.animal_rescue_service.controller;

import com.pawradise.animal_rescue_service.dto.ResourceRequirementCreateDTO;
import com.pawradise.animal_rescue_service.dto.ResourceRequirementResponseDTO;
import com.pawradise.animal_rescue_service.enums.ResourceStatus;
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
@RequestMapping("/api/rescue/resources")
@RequiredArgsConstructor
@Tag(name = "Rescue resources", description = "Besoins en ressources pour les missions")
public class ResourceRequirementController {

    private final ResourceRequirementService service;

    @PostMapping
    @Operation(summary = "Créer un besoin en ressource", description = "Ajoute un besoin matériel local rattaché à une mission.")
    @ApiResponse(responseCode = "201", description = "Besoin en ressource créé")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Mission introuvable")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public ResponseEntity<ResourceRequirementResponseDTO> create(
            @Valid @RequestBody ResourceRequirementCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @GetMapping
    @Operation(summary = "Lister les besoins en ressources", description = "Filtre optionnel par statut ou par identifiant de mission.")
    @ApiResponse(responseCode = "200", description = "Besoins en ressources trouvés")
    public List<ResourceRequirementResponseDTO> list(
            @RequestParam(required = false) ResourceStatus status,
            @RequestParam(required = false) Long missionId) {
        return service.findAll(status, missionId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un besoin en ressource par ID")
    @ApiResponse(responseCode = "200", description = "Besoin en ressource trouvé")
    @ApiResponse(responseCode = "404", description = "Besoin en ressource introuvable")
    public ResourceRequirementResponseDTO get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour un besoin en ressource")
    @ApiResponse(responseCode = "200", description = "Besoin en ressource mis à jour")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Besoin en ressource introuvable")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public ResourceRequirementResponseDTO update(
            @PathVariable Long id, @Valid @RequestBody ResourceRequirementCreateDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un besoin en ressource")
    @ApiResponse(responseCode = "204", description = "Besoin en ressource supprimé")
    @ApiResponse(responseCode = "404", description = "Besoin en ressource introuvable")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}