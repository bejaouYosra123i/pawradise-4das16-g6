package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.entities.*;
import com.pawradise.vetcare.exceptions.*;
import com.pawradise.vetcare.repositories.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare")
public class ConsultationController {
    private final ConsultationRepository consultations;
    private final AppointmentRepository appointments;
    private final MedicalRecordRepository records;
    private final VeterinarianRepository vets;

    public ConsultationController(ConsultationRepository c, AppointmentRepository a, MedicalRecordRepository r, VeterinarianRepository v) {
        consultations = c; appointments = a; records = r; vets = v;
    }

    @PutMapping("/appointments/{id}/veterinarian/{vetId}")
    public Appointment assign(@PathVariable("id") Long id, @PathVariable("vetId") Long vetId) {
        Appointment a = appointment(id);
        Veterinarian v = vets.findById(vetId).orElseThrow(() -> new ResourceNotFoundException("Veterinarian not found"));
        if (v.getStatus() != VeterinarianStatus.ACTIVE) throw new ConflictException("Veterinarian is not active");
        a.setVeterinarian(v);
        return appointments.save(a);
    }

    /** The first consultation of an animal creates its medical record. */
    @PostMapping("/appointments/{id}/consultation")
    @Transactional
    public Consultation consult(@PathVariable("id") Long id, @Valid @RequestBody Consultation body) {
        Appointment a = appointment(id);
        if (a.getStatus() == AppointmentStatus.CANCELLED) throw new ConflictException("Appointment is cancelled");
        if (consultations.existsByAppointmentId(id)) throw new ConflictException("Consultation already saved");
        MedicalRecord record = records.findAll().stream()
                .filter(r -> r.getAnimalId().equals(a.getAnimalId())).findFirst()
                .orElseGet(() -> { MedicalRecord r = new MedicalRecord(); r.setAnimalId(a.getAnimalId()); return records.save(r); });
        body.setId(null);
        body.setAppointment(a);
        body.setMedicalRecord(record);
        a.setStatus(AppointmentStatus.COMPLETED);
        return consultations.save(body);
    }

    @GetMapping("/animals/{animalId}/consultations")
    public List<Consultation> history(@PathVariable("animalId") Long animalId) {
        return consultations.findByMedicalRecordAnimalId(animalId);
    }

    private Appointment appointment(Long id) {
        return appointments.findById(id).orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
    }
}
