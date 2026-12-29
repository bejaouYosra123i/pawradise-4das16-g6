package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.entity.AnimalMatch;
import com.pawradise.lostandfoundservice.service.AnimalMatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
@Tag(name = "Animal Matches", description = "Correspondances automatiques entre signalements perdus et trouvés")
public class AnimalMatchController {

    private final AnimalMatchService service;

    public AnimalMatchController(AnimalMatchService service) {
        this.service = service;
    }

    // GET /api/matches/{reportId} -> 200 (matches), 204 (none), 404 (unknown report)
    @Operation(summary = "Lister les correspondances d'un signalement (204 si aucune)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des correspondances"),
            @ApiResponse(responseCode = "204", description = "Aucune correspondance"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @GetMapping("/{reportId}")
    public ResponseEntity<List<AnimalMatch>> findForReport(@PathVariable Long reportId) {
        List<AnimalMatch> result = service.findForReport(reportId);
        return result.isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(result);
    }

    // PUT /api/matches/{id}/confirm -> 200, 404, 409
    @Operation(summary = "Confirmer une correspondance")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Correspondance confirmée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Correspondance introuvable"),
            @ApiResponse(responseCode = "409", description = "Un des signalements est déjà clos ou retrouvé")
    })
    @PutMapping("/{id}/confirm")
    public AnimalMatch confirm(@PathVariable Long id) {
        return service.confirm(id);
    }

    // PUT /api/matches/{id}/reject -> 200, 404, 409
    @Operation(summary = "Rejeter une correspondance")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Correspondance rejetée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Correspondance introuvable"),
            @ApiResponse(responseCode = "409", description = "Correspondance déjà traitée")
    })
    @PutMapping("/{id}/reject")
    public AnimalMatch reject(@PathVariable Long id) {
        return service.reject(id);
    }

    @Operation(summary = "Supprimer une correspondance")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Correspondance supprimée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Correspondance introuvable")
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
