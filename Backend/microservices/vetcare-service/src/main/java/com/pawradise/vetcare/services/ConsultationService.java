package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.entities.Consultation;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.entities.VeterinarianStatus;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.ConsultationRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Business rules of consultations: who can treat, when, and on which medical record. */
@Service
@RequiredArgsConstructor
public class ConsultationService {

    private final ConsultationRepository consultations;
    private final AppointmentRepository appointments;
    private final MedicalRecordRepository records;
    private final VeterinarianRepository vets;

    @Transactional
    public Appointment assignVeterinarian(Long appointmentId, Long vetId) {
        Appointment a = appointment(appointmentId);
        if (a.getStatus() == AppointmentStatus.CANCELLED || a.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ConflictException("Appointment " + appointmentId + " is already " + a.getStatus());
        }
        Veterinarian v = vets.findById(vetId)
                .orElseThrow(() -> new ResourceNotFoundException("Veterinarian " + vetId + " not found"));
        if (v.getStatus() != VeterinarianStatus.ACTIVE) {
            throw new ConflictException("Veterinarian is not active");
        }
        if (Slots.clashes(appointments.findByVeterinarianId(vetId), appointmentId, a.getDateTime())) {
            throw new ConflictException("Veterinarian " + vetId
                    + " already has an appointment within " + Slots.MINUTES + " minutes");
        }
        a.setVeterinarian(v);
        return appointments.save(a);
    }

    /** The first consultation of an animal creates its medical record. */
    @Transactional
    public Consultation consult(Long appointmentId, Consultation body) {
        Appointment a = appointment(appointmentId);
        if (a.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ConflictException("Appointment is cancelled");
        }
        if (consultations.existsByAppointmentId(appointmentId)) {
            throw new ConflictException("Consultation already saved");
        }
        MedicalRecord record = records.findByAnimalId(a.getAnimalId())
                .orElseGet(() -> openRecord(a.getAnimalId()));
        body.setId(null);
        body.setAppointment(a);
        body.setMedicalRecord(record);
        a.setStatus(AppointmentStatus.COMPLETED);
        return consultations.save(body);
    }

    @Transactional(readOnly = true)
    public List<Consultation> history(Long animalId) {
        return consultations.findByMedicalRecordAnimalId(animalId);
    }

    private MedicalRecord openRecord(Long animalId) {
        MedicalRecord record = new MedicalRecord();
        record.setAnimalId(animalId);
        return records.save(record);
    }

    private Appointment appointment(Long id) {
        return appointments.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + id + " not found"));
    }
}
