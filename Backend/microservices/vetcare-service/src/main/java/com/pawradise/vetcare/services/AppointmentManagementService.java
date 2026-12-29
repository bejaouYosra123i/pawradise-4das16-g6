package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.dto.BookAppointmentRequest;
import com.pawradise.vetcare.entities.Veterinarian;
import com.pawradise.vetcare.entities.VeterinarianStatus;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import com.pawradise.vetcare.repositories.ConsultationRepository;
import com.pawradise.vetcare.repositories.VeterinarianRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentManagementService {

    private final AppointmentRepository repo;
    private final VeterinarianRepository vets;
    private final ConsultationRepository consultations;

    /** Ordinary booking: future date, free slot for the animal, active veterinarian if one is chosen. */
    @Transactional
    public Appointment book(BookAppointmentRequest r) {
        requireFuture(r.dateTime());
        requireFreeSlot(r.animalId(), null, r.dateTime());
        Appointment a = new Appointment();
        a.setAnimalId(r.animalId());
        a.setOwnerId(r.ownerId());
        a.setCreatedBy(CurrentUser.id());
        a.setDateTime(r.dateTime());
        a.setReason(r.reason());
        if (r.veterinarianId() != null) {
            Veterinarian v = vets.findById(r.veterinarianId()).orElseThrow(() ->
                    new ResourceNotFoundException("Veterinarian " + r.veterinarianId() + " not found"));
            if (v.getStatus() != VeterinarianStatus.ACTIVE) {
                throw new ConflictException("Veterinarian is not active");
            }
            requireFreeVeterinarian(v.getId(), null, r.dateTime());
            a.setVeterinarian(v);
        }
        return repo.save(a);
    }

    @Transactional(readOnly = true)
    public List<Appointment> list(Long animalId, AppointmentStatus status) {
        List<Appointment> all = animalId != null ? repo.findByAnimalId(animalId) : repo.findAll();
        return all.stream()
                .filter(a -> status == null || a.getStatus() == status)
                .sorted(Comparator.comparing(Appointment::getDateTime))
                .toList();
    }

    @Transactional(readOnly = true)
    public Appointment get(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + id + " not found"));
    }

    @Transactional
    public Appointment reschedule(Long id, LocalDateTime newDate) {
        requireOwnerOrAdmin(get(id));
        Appointment a = getActive(id);
        requireFuture(newDate);
        requireFreeSlot(a.getAnimalId(), a.getId(), newDate);
        if (a.getVeterinarian() != null) {
            requireFreeVeterinarian(a.getVeterinarian().getId(), a.getId(), newDate);
        }
        a.setDateTime(newDate);
        return repo.save(a);
    }

    @Transactional
    public Appointment cancel(Long id) {
        requireOwnerOrAdmin(get(id));
        Appointment a = getActive(id);
        a.setStatus(AppointmentStatus.CANCELLED);
        return repo.save(a);
    }

    @Transactional
    public Appointment complete(Long id) {
        Appointment a = getActive(id);
        a.setStatus(AppointmentStatus.COMPLETED);
        return repo.save(a);
    }

    /** An appointment that has a consultation is part of the medical history: it is kept. */
    @Transactional
    public void delete(Long id) {
        Appointment a = get(id);
        if (consultations.existsByAppointmentId(id)) {
            throw new ConflictException("Appointment " + id + " has a consultation: delete the consultation first");
        }
        repo.delete(a);
    }

    /** A user may only change the appointments they booked; an administrator may change any. */
    private void requireOwnerOrAdmin(Appointment a) {
        boolean creator = a.getCreatedBy() != null && a.getCreatedBy().equals(CurrentUser.id());
        if (!creator && !CurrentUser.isAdmin()) {
            throw new AccessDeniedException("You can only change appointments that you booked");
        }
    }

    private void requireFuture(LocalDateTime date) {
        if (!date.isAfter(LocalDateTime.now())) {
            throw new ConflictException("Date must be in the future");
        }
    }

    private void requireFreeSlot(Long animalId, Long ignoredId, LocalDateTime date) {
        if (Slots.clashes(repo.findByAnimalId(animalId), ignoredId, date)) {
            throw new ConflictException("Animal " + animalId
                    + " already has an appointment within " + Slots.MINUTES + " minutes");
        }
    }

    private void requireFreeVeterinarian(Long vetId, Long ignoredId, LocalDateTime date) {
        if (Slots.clashes(repo.findByVeterinarianId(vetId), ignoredId, date)) {
            throw new ConflictException("Veterinarian " + vetId
                    + " already has an appointment within " + Slots.MINUTES + " minutes");
        }
    }

    private Appointment getActive(Long id) {
        Appointment a = get(id);
        if (a.getStatus() != AppointmentStatus.SCHEDULED && a.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new ConflictException("Appointment " + id + " is already " + a.getStatus());
        }
        return a;
    }
}
