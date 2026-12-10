package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.exceptions.ConflictException;
import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentManagementService {

    private static final long SLOT_MINUTES = 30;

    private final AppointmentRepository repo;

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
        Appointment a = getActive(id);
        if (!newDate.isAfter(LocalDateTime.now())) {
            throw new ConflictException("New date must be in the future");
        }
        boolean clash = repo.findByAnimalId(a.getAnimalId()).stream()
                .filter(o -> !o.getId().equals(a.getId()))
                .filter(o -> o.getStatus() != AppointmentStatus.CANCELLED)
                .anyMatch(o -> Math.abs(Duration.between(o.getDateTime(), newDate).toMinutes()) < SLOT_MINUTES);
        if (clash) {
            throw new ConflictException("Animal " + a.getAnimalId()
                    + " already has an appointment within " + SLOT_MINUTES + " minutes");
        }
        a.setDateTime(newDate);
        return repo.save(a);
    }

    @Transactional
    public Appointment cancel(Long id) {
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

    private Appointment getActive(Long id) {
        Appointment a = get(id);
        if (a.getStatus() != AppointmentStatus.SCHEDULED && a.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new ConflictException("Appointment " + id + " is already " + a.getStatus());
        }
        return a;
    }
}
