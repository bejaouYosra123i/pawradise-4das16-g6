package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.dto.ClaimVerificationResult;
import com.pawradise.lostandfoundservice.entity.OwnershipClaim;
import com.pawradise.lostandfoundservice.service.ClaimVerificationService;
import com.pawradise.lostandfoundservice.service.OwnershipClaimService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Ownership Claims", description = "Réclamations de propriété, preuves, vérification et décision")
public class OwnershipClaimController {

    private final OwnershipClaimService service;
    private final ClaimVerificationService verificationService;

    public OwnershipClaimController(OwnershipClaimService service, ClaimVerificationService verificationService) {
        this.service = service;
        this.verificationService = verificationService;
    }

    // POST /api/reports/{id}/claims -> 201, 400, 404, 409
    @Operation(summary = "Déposer une réclamation de propriété sur un signalement trouvé")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Réclamation créée"),
            @ApiResponse(responseCode = "400", description = "Données invalides (claimantId, preuves requises)"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable"),
            @ApiResponse(responseCode = "409", description = "Réclamation impossible sur ce signalement ou doublon")
    })
    @PostMapping("/reports/{reportId}/claims")
    @ResponseStatus(HttpStatus.CREATED)
    public OwnershipClaim create(@PathVariable Long reportId, @RequestBody OwnershipClaim claim) {
        return service.create(reportId, claim);
    }

    @Operation(summary = "Lister les réclamations d'un signalement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des réclamations"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @GetMapping("/reports/{reportId}/claims")
    public List<OwnershipClaim> findByReport(@PathVariable Long reportId) {
        return service.findByReport(reportId);
    }

    @Operation(summary = "Consulter une réclamation par identifiant")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation trouvée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    @GetMapping("/claims/{id}")
    public OwnershipClaim findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @Operation(summary = "Mettre à jour une réclamation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation mise à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Champs non modifiables après vérification")
    })
    @PutMapping("/claims/{id}")
    public OwnershipClaim update(@PathVariable Long id, @RequestBody OwnershipClaim claim) {
        return service.update(id, claim);
    }

    @Operation(summary = "Supprimer une réclamation")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Réclamation supprimée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Une réclamation acceptée ne peut pas être supprimée")
    })
    @DeleteMapping("/claims/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @Operation(summary = "Vérifier les preuves d'une réclamation et calculer un score")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Résultat de la vérification"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    @PostMapping("/claims/{id}/verify")
    public ClaimVerificationResult verify(@PathVariable Long id) {
        return verificationService.verify(id);
    }

    @Operation(summary = "Accepter une réclamation et clôturer le signalement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation acceptée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Signalement déjà clôturé ou réclamation non vérifiée")
    })
    @PutMapping("/claims/{id}/accept")
    public OwnershipClaim accept(@PathVariable Long id) {
        return service.accept(id);
    }

    @Operation(summary = "Rejeter une réclamation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation rejetée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Transition non autorisée")
    })
    @PutMapping("/claims/{id}/reject")
    public OwnershipClaim reject(@PathVariable Long id) {
        return service.reject(id);
    }
}
