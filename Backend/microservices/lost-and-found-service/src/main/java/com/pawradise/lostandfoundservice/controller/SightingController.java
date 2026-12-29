package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.entity.Sighting;
import com.pawradise.lostandfoundservice.service.SightingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Sightings", description = "Témoignages / indices de visionnage liés aux signalements")
public class SightingController {

    private final SightingService service;

    public SightingController(SightingService service) {
        this.service = service;
    }

    @Operation(summary = "Ajouter un témoignage de visionnage à un signalement")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Témoignage créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides (observerId, seenAt)"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @PostMapping("/reports/{reportId}/sightings")
    @ResponseStatus(HttpStatus.CREATED)
    public Sighting create(@PathVariable Long reportId, @RequestBody Sighting sighting) {
        return service.create(reportId, sighting);
    }

    @Operation(summary = "Lister les témoignages d'un signalement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des témoignages"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Signalement introuvable")
    })
    @GetMapping("/reports/{reportId}/sightings")
    public List<Sighting> findByReport(@PathVariable Long reportId) {
        return service.findByReport(reportId);
    }

    @Operation(summary = "Consulter un témoignage par identifiant")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Témoignage trouvé"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Témoignage introuvable")
    })
    @GetMapping("/sightings/{id}")
    public Sighting findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @Operation(summary = "Mettre à jour un témoignage")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Témoignage mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Témoignage introuvable")
    })
    @PutMapping("/sightings/{id}")
    public Sighting update(@PathVariable Long id, @RequestBody Sighting sighting) {
        return service.update(id, sighting);
    }

    @Operation(summary = "Supprimer un témoignage")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Témoignage supprimé"),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Témoignage introuvable")
    })
    @DeleteMapping("/sightings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
