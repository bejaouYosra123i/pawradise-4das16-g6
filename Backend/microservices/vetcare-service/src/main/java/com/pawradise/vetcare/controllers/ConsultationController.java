package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.dto.ConsultationUpdateRequest;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.Consultation;
import com.pawradise.vetcare.services.ConsultationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vetcare")
@RequiredArgsConstructor
@Tag(name = "Consultations", description = "Veterinarian assignment, consultations and history")
public class ConsultationController {

    private final ConsultationService service;

    @Operation(summary = "Assign an active, available veterinarian to an appointment")
    @PutMapping("/appointments/{id}/veterinarian/{vetId}")
    public Appointment assign(@PathVariable("id") Long id, @PathVariable("vetId") Long vetId) {
        return service.assignVeterinarian(id, vetId);
    }

    @Operation(summary = "Save the consultation of an appointment; creates the medical record if needed")
    @PostMapping("/appointments/{id}/consultation")
    @ResponseStatus(HttpStatus.CREATED)
    public Consultation consult(@PathVariable("id") Long id, @Valid @RequestBody Consultation body) {
        return service.consult(id, body);
    }

    @Operation(summary = "Consultation history of an animal")
    @GetMapping("/animals/{animalId}/consultations")
    public List<Consultation> history(@PathVariable("animalId") Long animalId) {
        return service.history(animalId);
    }

    @Operation(summary = "Get a consultation by id")
    @GetMapping("/consultations/{id}")
    public Consultation get(@PathVariable("id") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Correct the diagnosis, severity or weight of a consultation")
    @PutMapping("/consultations/{id}")
    public Consultation update(@PathVariable("id") Long id, @Valid @RequestBody ConsultationUpdateRequest r) {
        return service.update(id, r);
    }

    @Operation(summary = "Delete a consultation")
    @DeleteMapping("/consultations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}
