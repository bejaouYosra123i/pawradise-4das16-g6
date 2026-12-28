package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.dto.MedicalRecordRequest;
import com.pawradise.vetcare.dto.MedicalRecordUpdateRequest;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.services.MedicalRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
@Tag(name = "Medical records", description = "One medical record per animal")
public class MedicalRecordController {

    private final MedicalRecordService service;

    @Operation(summary = "Create the medical record of an animal")
    @PostMapping("/medical-records")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicalRecord create(@Valid @RequestBody MedicalRecordRequest r) {
        return service.create(r);
    }

    @Operation(summary = "List medical records")
    @GetMapping("/medical-records")
    public List<MedicalRecord> list() { return service.findAll(); }

    @Operation(summary = "Get a medical record by id")
    @GetMapping("/medical-records/{id}")
    public MedicalRecord get(@PathVariable Long id) { return service.findById(id); }

    @Operation(summary = "Update a medical record")
    @PutMapping("/medical-records/{id}")
    public MedicalRecord update(@PathVariable Long id, @Valid @RequestBody MedicalRecordUpdateRequest r) {
        return service.update(id, r);
    }

    @Operation(summary = "Delete a medical record and its vaccinations")
    @DeleteMapping("/medical-records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }

    // Called by the Adoption service (REST)
    @Operation(summary = "Get the medical record of an animal (used by other services)")
    @GetMapping("/animals/{animalId}/medical-record")
    public MedicalRecord byAnimal(@PathVariable Long animalId) {
        return service.findByAnimalId(animalId);
    }
}
