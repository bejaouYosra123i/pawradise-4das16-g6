package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.dto.TreatmentEstimate;
import com.pawradise.vetcare.dto.TreatmentEstimateRequest;
import com.pawradise.vetcare.services.TreatmentEstimateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
@Tag(name = "Treatment estimates", description = "Cost and funding of a treatment")
public class TreatmentEstimateController {

    private final TreatmentEstimateService service;

    @Operation(summary = "Estimate a treatment cost against shelter funds (calls Marketplace and Donation)")
    @PostMapping("/treatment-estimates")
    public TreatmentEstimate estimate(@Valid @RequestBody TreatmentEstimateRequest r) {
        return service.estimate(r);
    }
}
