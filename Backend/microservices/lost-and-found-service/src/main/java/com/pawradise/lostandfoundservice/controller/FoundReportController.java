package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.security.ReportViews;

import com.pawradise.lostandfoundservice.dto.AdoptionTransferResult;
import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.service.AdoptionTransferService;
import com.pawradise.lostandfoundservice.service.FoundReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/found-reports")
@Tag(name = "Found Reports", description = "Signalements d'animaux trouvés, transfert adoption/sauvetage et suppression (ADMIN)")
public class FoundReportController {

    private final FoundReportService service;
    private final AdoptionTransferService adoptionTransferService;

    public FoundReportController(FoundReportService service, AdoptionTransferService adoptionTransferService) {
        this.service = service;
        this.adoptionTransferService = adoptionTransferService;
    }

    @Operation(summary = "Créer un signalement d'animal trouvé")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Signalement créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides (animalType, coordonnées)"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FoundReport create(@RequestBody FoundReport report) {
        return service.create(report);
    }

    @Operation(summary = "Lister tous les signalements d'animaux trouvés")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des signalements trouvés"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping
    public List<Object> findAll() {
        return ReportViews.reports(service.findAll());
    }

    @Operation(summary = "Consulter un signalement d'animal trouvé par identifiant")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Signalement trouvé"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @GetMapping("/{id}")
    public Object findById(@PathVariable Long id) {
        return ReportViews.report(service.findById(id));
    }

    @Operation(summary = "Mettre à jour un signalement d'animal trouvé")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Signalement mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @PutMapping("/{id}")
    public FoundReport update(@PathVariable Long id, @RequestBody FoundReport report) {
        return service.update(id, report);
    }

    @Operation(summary = "Transférer un animal trouvé vers le service Adoption")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transfert vers l'adoption effectué"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable"),
            @ApiResponse(responseCode = "409", description = "Conditions de transfert non remplies"),
            @ApiResponse(responseCode = "503", description = "Service Adoption indisponible")
    })
    @PostMapping("/{id}/transfer-to-adoption")
    public AdoptionTransferResult transferToAdoption(@PathVariable Long id) {
        return adoptionTransferService.transfer(id);
    }

    @Operation(summary = "Demander une intervention du service Animal Rescue pour un animal blessé")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Demande de sauvetage enregistrée et événement publié"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable"),
            @ApiResponse(responseCode = "409", description = "Animal non blessé ou sauvetage déjà demandé")
    })
    @PostMapping("/{id}/rescue")
    public FoundReport requestRescue(@PathVariable Long id) {
        return service.requestRescue(id);
    }

    @Operation(summary = "Supprimer un signalement d'animal trouvé (ADMIN uniquement)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Signalement supprimé"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis pour supprimer un signalement"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
