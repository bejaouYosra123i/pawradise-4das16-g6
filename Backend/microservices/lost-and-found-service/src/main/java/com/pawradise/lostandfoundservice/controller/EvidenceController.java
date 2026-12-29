package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.entity.Evidence;
import com.pawradise.lostandfoundservice.service.EvidenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Evidences", description = "Pièces justificatives (photo, dossier vétérinaire, puce) des témoignages et réclamations")
public class EvidenceController {

    private final EvidenceService service;

    public EvidenceController(EvidenceService service) {
        this.service = service;
    }

    @Operation(summary = "Ajouter une preuve à un témoignage")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Preuve créée"),
            @ApiResponse(responseCode = "400", description = "Preuve invalide (type, fileUrl, score)"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Témoignage introuvable")
    })
    @PostMapping("/sightings/{sightingId}/evidences")
    @ResponseStatus(HttpStatus.CREATED)
    public Evidence addToSighting(@PathVariable Long sightingId, @RequestBody Evidence evidence) {
        return service.addToSighting(sightingId, evidence);
    }

    @Operation(summary = "Lister les preuves d'un témoignage")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des preuves"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Témoignage introuvable")
    })
    @GetMapping("/sightings/{sightingId}/evidences")
    public List<Evidence> findBySighting(@PathVariable Long sightingId) {
        return service.findBySighting(sightingId);
    }

    @Operation(summary = "Ajouter une preuve à une réclamation de propriété")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Preuve créée"),
            @ApiResponse(responseCode = "400", description = "Preuve invalide (type, fileUrl, score)"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    @PostMapping("/claims/{claimId}/evidences")
    @ResponseStatus(HttpStatus.CREATED)
    public Evidence addToClaim(@PathVariable Long claimId, @RequestBody Evidence evidence) {
        return service.addToClaim(claimId, evidence);
    }

    @Operation(summary = "Lister les preuves d'une réclamation de propriété")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des preuves"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    @GetMapping("/claims/{claimId}/evidences")
    public List<Evidence> findByClaim(@PathVariable Long claimId) {
        return service.findByClaim(claimId);
    }

    @Operation(summary = "Consulter une preuve par identifiant")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Preuve trouvée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Preuve introuvable")
    })
    @GetMapping("/evidences/{id}")
    public Evidence findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @Operation(summary = "Mettre à jour une preuve")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Preuve mise à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Preuve introuvable")
    })
    @PutMapping("/evidences/{id}")
    public Evidence update(@PathVariable Long id, @RequestBody Evidence evidence) {
        return service.update(id, evidence);
    }

    @Operation(summary = "Supprimer une preuve")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Preuve supprimée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Preuve introuvable"),
            @ApiResponse(responseCode = "409", description = "Une réclamation doit conserver au moins une preuve")
    })
    @DeleteMapping("/evidences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
