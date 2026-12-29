package com.pawradise.animal_rescue_service.controller;

import com.pawradise.animal_rescue_service.dto.RescueTeamCreateDTO;
import com.pawradise.animal_rescue_service.dto.RescueTeamResponseDTO;
import com.pawradise.animal_rescue_service.enums.TeamStatus;
import com.pawradise.animal_rescue_service.service.RescueTeamService;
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
@RequestMapping("/api/rescue/teams")
@RequiredArgsConstructor
@Tag(name = "Rescue teams", description = "Équipes et disponibilités de sauvetage")
public class RescueTeamController {

    private final RescueTeamService service;

    @PostMapping
    @Operation(summary = "Créer une équipe de sauvetage", description = "Enregistre une équipe VET, ASSOCIATION ou VOLUNTEER (rôle RESCUE_SERVICE ou ADMIN).")
    @ApiResponse(responseCode = "201", description = "Équipe créée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public ResponseEntity<RescueTeamResponseDTO> create(
            @Valid @RequestBody RescueTeamCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @GetMapping
    @Operation(summary = "Lister les équipes", description = "Liste les équipes avec filtre optionnel par disponibilité.")
    @ApiResponse(responseCode = "200", description = "Équipes trouvées")
    public List<RescueTeamResponseDTO> list(
            @RequestParam(required = false) TeamStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une équipe par ID")
    @ApiResponse(responseCode = "200", description = "Équipe trouvée")
    @ApiResponse(responseCode = "404", description = "Équipe introuvable")
    public RescueTeamResponseDTO get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour une équipe")
    @ApiResponse(responseCode = "200", description = "Équipe mise à jour")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Équipe introuvable")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public RescueTeamResponseDTO update(
            @PathVariable Long id, @Valid @RequestBody RescueTeamCreateDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une équipe", description = "Supprime une équipe qui n'est rattachée à aucune mission.")
    @ApiResponse(responseCode = "204", description = "Équipe supprimée")
    @ApiResponse(responseCode = "404", description = "Équipe introuvable")
    @ApiResponse(responseCode = "409", description = "L'équipe est liée à une mission")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}