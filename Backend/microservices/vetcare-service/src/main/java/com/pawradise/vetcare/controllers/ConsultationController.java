package com.pawradise.vetcare.controllers;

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
public class ConsultationController {

    private final ConsultationService service;

    @PutMapping("/appointments/{id}/veterinarian/{vetId}")
    public Appointment assign(@PathVariable("id") Long id, @PathVariable("vetId") Long vetId) {
        return service.assignVeterinarian(id, vetId);
    }

    @PostMapping("/appointments/{id}/consultation")
    @ResponseStatus(HttpStatus.CREATED)
    public Consultation consult(@PathVariable("id") Long id, @Valid @RequestBody Consultation body) {
        return service.consult(id, body);
    }

    @GetMapping("/animals/{animalId}/consultations")
    public List<Consultation> history(@PathVariable("animalId") Long animalId) {
        return service.history(animalId);
    }
}
