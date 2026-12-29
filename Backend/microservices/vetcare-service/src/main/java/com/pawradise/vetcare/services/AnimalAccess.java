package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

/**
 * A user may read the medical data of an animal once an appointment they booked was confirmed or completed,
 * which only staff can do. Booking alone gives no access. An administrator reads all.
 */
@Component
@RequiredArgsConstructor
public class AnimalAccess {

    private final AppointmentRepository appointments;

    public void require(Long animalId) {
        if (!CurrentUser.isAdmin() && appointments.findByAnimalId(animalId).stream().noneMatch(this::grantsAccess)) {
            throw new AccessDeniedException("You can only read the data of your own animals");
        }
    }

    public <T> List<T> visible(List<T> items, Function<T, Long> animalId) {
        if (CurrentUser.isAdmin()) {
            return items;
        }
        var mine = appointments.findAll().stream()
                .filter(this::grantsAccess)
                .map(Appointment::getAnimalId)
                .toList();
        return items.stream().filter(item -> mine.contains(animalId.apply(item))).toList();
    }

    /** An appointment itself stays visible to the person who booked it, whatever its status. */
    public void requireBooker(Appointment appointment) {
        if (!CurrentUser.isAdmin() && !bookedByCaller(appointment)) {
            throw new AccessDeniedException("You can only read your own appointments");
        }
    }

    public List<Appointment> ownAppointments(List<Appointment> items) {
        return CurrentUser.isAdmin() ? items : items.stream().filter(this::bookedByCaller).toList();
    }

    private boolean grantsAccess(Appointment a) {
        return bookedByCaller(a)
                && (a.getStatus() == AppointmentStatus.CONFIRMED || a.getStatus() == AppointmentStatus.COMPLETED);
    }

    private boolean bookedByCaller(Appointment a) {
        return a.getCreatedBy() != null && a.getCreatedBy().equals(CurrentUser.id());
    }
}
