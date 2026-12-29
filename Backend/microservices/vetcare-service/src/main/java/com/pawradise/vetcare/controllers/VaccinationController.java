package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.dto.VaccinationRequest;
import com.pawradise.vetcare.dto.VaccinationResponse;
import com.pawradise.vetcare.dto.VaccinationStatusResponse;
import com.pawradise.vetcare.services.VaccinationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
@Tag(name = "Vaccinations", description = "Vaccination history and status")
public class VaccinationController {

    private final VaccinationService service;

    @Operation(summary = "Record a vaccination")
    @PostMapping("/vaccinations")
    @ResponseStatus(HttpStatus.CREATED)
    public VaccinationResponse add(@Valid @RequestBody VaccinationRequest r) {
        return service.add(r);
    }

    @Operation(summary = "List vaccinations, optionally by animal")
    @GetMapping("/vaccinations")
    public List<VaccinationResponse> list(@RequestParam(required = false) Long animalId) {
        return service.list(animalId);
    }

    @Operation(summary = "Get a vaccination by id")
    @GetMapping("/vaccinations/{id}")
    public VaccinationResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Correct a vaccination")
    @PutMapping("/vaccinations/{id}")
    public VaccinationResponse update(@PathVariable Long id, @Valid @RequestBody VaccinationRequest r) {
        return service.update(id, r);
    }

    @Operation(summary = "Delete a vaccination")
    @DeleteMapping("/vaccinations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    // Called by the Adoption service (REST)
    @Operation(summary = "Vaccination status of an animal (used by other services)")
    @GetMapping("/animals/{animalId}/vaccination-status")
    public VaccinationStatusResponse status(@PathVariable Long animalId) {
        return service.status(animalId);
    }
}
