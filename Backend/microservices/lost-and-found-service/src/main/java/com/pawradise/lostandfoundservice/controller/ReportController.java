package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.security.ReportViews;
import com.pawradise.lostandfoundservice.dto.HandoverResult;
import com.pawradise.lostandfoundservice.dto.NearbyReport;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.HandoverDecision;
import com.pawradise.lostandfoundservice.service.HandoverService;
import com.pawradise.lostandfoundservice.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Endpoints shared by lost and found reports: list, search, nearby, status.
 * Sightings -> SightingController, claims -> OwnershipClaimController.
 */
@RestController
@RequestMapping("/api/reports")
@Tag(name = "Reports", description = "Consultation, recherche, statut et remise des signalements perdus/trouvés")
public class ReportController {

    private final ReportService service;
    private final HandoverService handoverService;

    public ReportController(ReportService service, HandoverService handoverService) {
        this.service = service;
        this.handoverService = handoverService;
    }

    @Operation(summary = "Lister tous les signalements (perdus et trouvés)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des signalements"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping
    public List<Object> findAll() {
        return ReportViews.reports(service.findAll());
    }

    // GET /api/reports/search?type=LOST&animalType=dog&color=black&city=tunis&status=OPEN -> 200, 400
    @Operation(summary = "Rechercher des signalements par critères (type, espèce, race, couleur, taille, ville, statut)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Signalements correspondants"),
            @ApiResponse(responseCode = "400", description = "Critère de filtre invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping("/search")
    public List<Object> search(@RequestParam(required = false) String type,
                               @RequestParam(required = false) String animalType,
                               @RequestParam(required = false) String breed,
                               @RequestParam(required = false) String color,
                               @RequestParam(required = false) String size,
                               @RequestParam(required = false) String city,
                               @RequestParam(required = false) String status) {
        return ReportViews.reports(service.search(type, animalType, breed, color, size, city, status));
    }

    // GET /api/reports/nearby?lat=36.8&lng=10.18&radiusKm=5&type=FOUND -> 200, 400
    @Operation(summary = "Trouver les signalements à proximité d'un point géographique")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Signalements proches avec distance"),
            @ApiResponse(responseCode = "400", description = "Coordonnées ou rayon invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
    @GetMapping("/nearby")
    public List<ReportViews.NearbyView> nearby(@RequestParam(required = false) Double lat,
                                     @RequestParam(required = false) Double lng,
                                     @RequestParam(required = false) Double radiusKm,
                                     @RequestParam(required = false) String type) {
        return service.nearby(lat, lng, radiusKm, type).stream().map(ReportViews::nearby).toList();
    }

    @Operation(summary = "Consulter un signalement par identifiant")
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

    // PUT /api/reports/{id}/status  body: {"status":"RECOVERED"} -> 200, 400, 404, 409
    @Operation(summary = "Mettre à jour le statut d'un signalement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statut mis à jour"),
            @ApiResponse(responseCode = "400", description = "Statut manquant ou invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable"),
            @ApiResponse(responseCode = "409", description = "Transition de statut non autorisée")
    })
    @PutMapping("/{id}/status")
    public Report updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return service.updateStatus(id, body.get("status"));
    }

    @Operation(summary = "Évaluer la remise de l'animal à son propriétaire (handover)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Décision de remise évaluée"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable"),
            @ApiResponse(responseCode = "409", description = "Remise bloquée par une condition non remplie")
    })
    @PutMapping("/{id}/handover")
    public ResponseEntity<HandoverResult> handover(@PathVariable Long id) {
        HandoverResult result = handoverService.evaluate(id);
        if (result.decision() == HandoverDecision.BLOCKED) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
        }
        return ResponseEntity.ok(result);
    }
}
