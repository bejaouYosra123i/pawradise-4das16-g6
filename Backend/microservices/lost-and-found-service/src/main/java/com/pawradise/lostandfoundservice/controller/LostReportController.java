package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.security.ReportViews;

import com.pawradise.lostandfoundservice.dto.UrgentLostReport;
import com.pawradise.lostandfoundservice.entity.LostReport;
import com.pawradise.lostandfoundservice.service.LostReportService;
import com.pawradise.lostandfoundservice.service.MedicalPriorityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lost-reports")
@Tag(name = "Lost Reports", description = "Signalements d'animaux perdus, priorité médicale et suppression (ADMIN)")
public class LostReportController {

    private final LostReportService service;
    private final MedicalPriorityService medicalPriorityService;

    public LostReportController(LostReportService service, MedicalPriorityService medicalPriorityService) {
        this.service = service;
        this.medicalPriorityService = medicalPriorityService;
    }

    @Operation(summary = "Créer un signalement d'animal perdu")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Signalement créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides (animalType, coordonnées)"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LostReport create(@RequestBody LostReport report) {
        return service.create(report);
    }

    @Operation(summary = "Lister tous les signalements d'animaux perdus")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des signalements perdus"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping
    public List<Object> findAll() {
        return ReportViews.reports(service.findAll());
    }

    @Operation(summary = "Consulter un signalement d'animal perdu par identifiant")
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

    @Operation(summary = "Mettre à jour un signalement d'animal perdu")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Signalement mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @PutMapping("/{id}")
    public LostReport update(@PathVariable Long id, @RequestBody LostReport report) {
        return service.update(id, report);
    }

    @Operation(summary = "Lancer la vérification de priorité médicale sur un signalement perdu")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vérification effectuée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable"),
            @ApiResponse(responseCode = "409", description = "Signalement déjà clôturé")
    })
    @PostMapping("/{id}/medical-check")
    public LostReport medicalCheck(@PathVariable Long id) {
        return medicalPriorityService.runCheck(id);
    }

    @Operation(summary = "Lister les signalements perdus avec priorité médicale urgente")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des signalements urgents"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping("/urgent")
    public List<ReportViews.UrgentView> urgent() {
        return medicalPriorityService.findUrgent().stream().map(ReportViews::urgent).toList();
    }

    @Operation(summary = "Supprimer un signalement d'animal perdu (ADMIN uniquement)")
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
