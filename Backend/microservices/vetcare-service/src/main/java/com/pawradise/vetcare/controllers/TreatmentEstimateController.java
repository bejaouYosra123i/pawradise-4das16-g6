package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.TreatmentEstimate;
import com.pawradise.vetcare.dto.TreatmentEstimateRequest;
import com.pawradise.vetcare.services.TreatmentEstimateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
public class TreatmentEstimateController {

    private final TreatmentEstimateService service;

    @PostMapping("/treatment-estimates")
    public TreatmentEstimate estimate(@Valid @RequestBody TreatmentEstimateRequest r) {
        return service.estimate(r);
    }
}
