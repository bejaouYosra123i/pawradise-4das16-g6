package com.pawradise.vetcare.services;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.repositories.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

/** A user may read the data of the animals they booked an appointment for; an administrator reads all. */
@Component
@RequiredArgsConstructor
public class AnimalAccess {

    private final AppointmentRepository appointments;

    public void require(Long animalId) {
        if (!CurrentUser.isAdmin() && appointments.findByAnimalId(animalId).stream().noneMatch(this::bookedByCaller)) {
            throw new AccessDeniedException("You can only read the data of your own animals");
        }
    }

    public <T> List<T> visible(List<T> items, Function<T, Long> animalId) {
        if (CurrentUser.isAdmin()) {
            return items;
        }
        var mine = appointments.findAll().stream()
                .filter(this::bookedByCaller)
                .map(Appointment::getAnimalId)
                .toList();
        return items.stream().filter(item -> mine.contains(animalId.apply(item))).toList();
    }

    private boolean bookedByCaller(Appointment a) {
        return a.getCreatedBy() != null && a.getCreatedBy().equals(CurrentUser.id());
    }
}
