package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.dto.ClearanceReport;
import com.pawradise.vetcare.services.AdoptionClearanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
@Tag(name = "Adoption clearance", description = "Medical green light before an adoption")
public class AdoptionClearanceController {

    private final AdoptionClearanceService service;

    @Operation(summary = "Check whether an animal is medically cleared for adoption (calls Adoption and Animal Rescue)")
    @GetMapping("/adoption-clearance/{annonceId}")
    public ClearanceReport clearance(@PathVariable Long annonceId) {
        return service.evaluate(annonceId);
    }
}
