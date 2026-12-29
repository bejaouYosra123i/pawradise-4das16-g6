package com.pawradise.animal_rescue_service.controller;

import com.pawradise.animal_rescue_service.dto.RescueRequestCreateDTO;
import com.pawradise.animal_rescue_service.dto.RescueRequestResponseDTO;
import com.pawradise.animal_rescue_service.enums.RequestStatus;
import com.pawradise.animal_rescue_service.service.RescueRequestService;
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
@RequestMapping("/api/rescue/requests")
@RequiredArgsConstructor
@Tag(name = "Rescue requests", description = "Signalements d'animaux nécessitant un sauvetage")
public class RescueRequestController {

    private final RescueRequestService service;

    @PostMapping
    @Operation(summary = "Créer un signalement de sauvetage", description = "Accessible aux rôles USER, RESCUE_SERVICE ou ADMIN ; calcule le score de triage.")
    @ApiResponse(responseCode = "201", description = "Signalement créé")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public ResponseEntity<RescueRequestResponseDTO> create(
            @Valid @RequestBody RescueRequestCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @GetMapping
    @Operation(summary = "Lister les signalements", description = "Retourne les signalements avec filtre optionnel par statut (rôle RESCUE_SERVICE ou ADMIN).")
    @ApiResponse(responseCode = "200", description = "Signalements trouvés")
    public List<RescueRequestResponseDTO> list(
            @RequestParam(required = false) RequestStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un signalement par ID", description = "Retourne le détail d'un signalement (rôle RESCUE_SERVICE ou ADMIN).")
    @ApiResponse(responseCode = "200", description = "Signalement trouvé")
    @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    public RescueRequestResponseDTO get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour un signalement", description = "Met à jour le signalement et recalcule son score d'urgence.")
    @ApiResponse(responseCode = "200", description = "Signalement mis à jour")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    @ApiResponse(responseCode = "409", description = "Conflit métier")
    public RescueRequestResponseDTO update(
            @PathVariable Long id, @Valid @RequestBody RescueRequestCreateDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un signalement", description = "Supprime un signalement qui n'est pas encore lié à une mission.")
    @ApiResponse(responseCode = "204", description = "Signalement supprimé")
    @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    @ApiResponse(responseCode = "409", description = "Signalement déjà lié à une mission")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
