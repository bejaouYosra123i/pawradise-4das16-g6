package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.ClearanceReport;
import com.pawradise.vetcare.services.AdoptionClearanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
public class AdoptionClearanceController {

    private final AdoptionClearanceService service;

    @GetMapping("/adoption-clearance/{annonceId}")
    public ClearanceReport clearance(@PathVariable Long annonceId) {
        return service.evaluate(annonceId);
    }
}
