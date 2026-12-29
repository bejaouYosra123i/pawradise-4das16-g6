package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Parameter;
import com.pawradise.vetcare.services.AnimalAccess;
import com.pawradise.vetcare.dto.MedicalRecordResponse;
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
    private final AnimalAccess access;

    @Operation(summary = "Create the medical record of an animal")
    @PostMapping("/medical-records")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicalRecordResponse create(@Valid @RequestBody MedicalRecordRequest r) {
        return MedicalRecordResponse.from(service.create(r));
    }

    @Operation(summary = "List medical records")
    @GetMapping("/medical-records")
    public List<MedicalRecordResponse> list() { return access.visible(service.findAll(), r -> r.getAnimalId()).stream().map(MedicalRecordResponse::from).toList(); }

    @Operation(summary = "Get a medical record by id")
    @GetMapping("/medical-records/{id}")
    public MedicalRecordResponse get(@PathVariable Long id) {
        var record = service.findById(id);
        access.require(record.getAnimalId());
        return MedicalRecordResponse.from(record);
    }

    @Operation(summary = "Update a medical record")
    @PutMapping("/medical-records/{id}")
    public MedicalRecordResponse update(@PathVariable Long id, @Valid @RequestBody MedicalRecordUpdateRequest r) {
        return MedicalRecordResponse.from(service.update(id, r));
    }

    @Operation(summary = "Delete a medical record and its vaccinations")
    @DeleteMapping("/medical-records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }

    // Called by the Adoption service (REST)
    @Operation(summary = "Get the medical record of an animal (used by other services)")
    @GetMapping("/animals/{animalId}/medical-record")
    public MedicalRecordResponse byAnimal(@PathVariable Long animalId,
            @Parameter(hidden = true) @RequestHeader(name = "X-Via-Gateway", required = false) String viaGateway) {
        // Added by the Gateway. Calls between services do not carry it.
        if (viaGateway != null) {
            access.require(animalId);
        }
        return MedicalRecordResponse.from(service.findByAnimalId(animalId));
    }
}
