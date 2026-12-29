package com.pawradise.vetcare.services;

import com.pawradise.vetcare.client.AnimalRescueClient;
import com.pawradise.vetcare.dto.AppointmentRequest;
import com.pawradise.vetcare.dto.RescueRequestDto;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.entities.MedicalRecord;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.MedicalRecordRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final int SLOT_MINUTES = 30;

    private final AppointmentRepository appointmentRepo;
    private final MedicalRecordRepository recordRepo;
    private final AnimalRescueClient rescueClient;

    /** Feature 1 (sync, calls Animal Rescue): book from a rescue request, urgency-aware */
    @Transactional
    public Appointment bookFromRescueRequest(AppointmentRequest r) {
        RescueRequestDto req = fetchRequest(r.rescueRequestId());
        if (req.animalId() == null) {
            throw new ConflictException("Rescue request " + req.id() + " is not linked to an animal yet");
        }

        String level = req.urgencyLevel();
        boolean urgent = "HIGH".equals(level) || "CRITICAL".equals(level);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime when = r.dateTime();
        if (urgent) {
            LocalDateTime earliest = now.plusHours(1);
            if (when == null || when.isAfter(earliest)) when = earliest;
        }
        if (when == null) {
            throw new ConflictException("dateTime is required for a non-urgent request");
        }
        if (!when.isAfter(now)) {
            throw new ConflictException("Appointment date must be in the future");
        }

        boolean busy = appointmentRepo.existsByAnimalIdAndDateTimeBetweenAndStatusNot(
                req.animalId(), when.minusMinutes(SLOT_MINUTES), when.plusMinutes(SLOT_MINUTES),
                AppointmentStatus.CANCELLED);
        if (busy) {
            throw new ConflictException("Animal " + req.animalId()
                    + " already has an appointment within " + SLOT_MINUTES + " minutes");
        }

        // first visit => open the medical record automatically
        if (!recordRepo.existsByAnimalId(req.animalId())) {
            MedicalRecord m = new MedicalRecord();
            m.setAnimalId(req.animalId());
            recordRepo.save(m);
        }

        Appointment a = new Appointment();
        a.setAnimalId(req.animalId());
        a.setOwnerId(r.ownerId());
        a.setCreatedBy(CurrentUser.id());
        a.setDateTime(when);
        a.setStatus(urgent ? AppointmentStatus.CONFIRMED : AppointmentStatus.SCHEDULED);
        a.setReason((urgent ? "[" + level + "] " : "") + (r.reason() == null ? "" : r.reason()));
        return appointmentRepo.save(a);
    }

    private RescueRequestDto fetchRequest(Long id) {
        try {
            return rescueClient.getRequest(id);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Rescue request " + id + " not found in Animal Rescue");
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Animal Rescue service is unavailable");
        }
    }
}
