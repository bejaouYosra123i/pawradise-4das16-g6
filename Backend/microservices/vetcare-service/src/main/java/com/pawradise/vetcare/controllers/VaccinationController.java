package com.pawradise.vetcare.controllers;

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
public class VaccinationController {

    private final VaccinationService service;

    @PostMapping("/vaccinations")
    @ResponseStatus(HttpStatus.CREATED)
    public VaccinationResponse add(@Valid @RequestBody VaccinationRequest r) {
        return service.add(r);
    }

    @GetMapping("/vaccinations")
    public List<VaccinationResponse> list(@RequestParam(required = false) Long animalId) {
        return service.list(animalId);
    }

    @GetMapping("/vaccinations/{id}")
    public VaccinationResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/vaccinations/{id}")
    public VaccinationResponse update(@PathVariable Long id, @Valid @RequestBody VaccinationRequest r) {
        return service.update(id, r);
    }

    @DeleteMapping("/vaccinations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    // Called by the Adoption service (REST)
    @GetMapping("/animals/{animalId}/vaccination-status")
    public VaccinationStatusResponse status(@PathVariable Long animalId) {
        return service.status(animalId);
    }
}
