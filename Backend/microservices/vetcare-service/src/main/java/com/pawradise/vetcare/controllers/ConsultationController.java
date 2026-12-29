package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.services.AnimalAccess;
import com.pawradise.vetcare.dto.ConsultationRequest;
import com.pawradise.vetcare.dto.ConsultationResponse;
import com.pawradise.vetcare.dto.AppointmentResponse;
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
    private final AnimalAccess access;

    @Operation(summary = "Assign an active, available veterinarian to an appointment")
    @PutMapping("/appointments/{id}/veterinarian/{vetId}")
    public AppointmentResponse assign(@PathVariable("id") Long id, @PathVariable("vetId") Long vetId) {
        return AppointmentResponse.from(service.assignVeterinarian(id, vetId));
    }

    @Operation(summary = "Save the consultation of an appointment; creates the medical record if needed")
    @PostMapping("/appointments/{id}/consultation")
    @ResponseStatus(HttpStatus.CREATED)
    public ConsultationResponse consult(@PathVariable("id") Long id, @Valid @RequestBody ConsultationRequest r) {
        Consultation consultation = new Consultation();
        consultation.setDiagnosis(r.diagnosis());
        consultation.setSeverity(r.severity());
        consultation.setWeightKg(r.weightKg());
        return ConsultationResponse.from(service.consult(id, consultation));
    }

    @Operation(summary = "Consultation history of an animal")
    @GetMapping("/animals/{animalId}/consultations")
    public List<ConsultationResponse> history(@PathVariable("animalId") Long animalId) {
        access.require(animalId);
        return service.history(animalId).stream().map(ConsultationResponse::from).toList();
    }

    @Operation(summary = "Get a consultation by id")
    @GetMapping("/consultations/{id}")
    public ConsultationResponse get(@PathVariable("id") Long id) {
        var consultation = service.get(id);
        access.require(consultation.getMedicalRecord().getAnimalId());
        return ConsultationResponse.from(consultation);
    }

    @Operation(summary = "Correct the diagnosis, severity or weight of a consultation")
    @PutMapping("/consultations/{id}")
    public ConsultationResponse update(@PathVariable("id") Long id, @Valid @RequestBody ConsultationUpdateRequest r) {
        return ConsultationResponse.from(service.update(id, r));
    }

    @Operation(summary = "Delete a consultation")
    @DeleteMapping("/consultations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}
