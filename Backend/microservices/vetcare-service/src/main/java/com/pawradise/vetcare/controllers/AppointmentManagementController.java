package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.BookAppointmentRequest;
import com.pawradise.vetcare.dto.RescheduleRequest;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.entities.AppointmentStatus;
import com.pawradise.vetcare.services.AppointmentManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/vetcare/appointments")
@RequiredArgsConstructor
public class AppointmentManagementController {

    private final AppointmentManagementService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment book(@Valid @RequestBody BookAppointmentRequest r) {
        return service.book(r);
    }

    @GetMapping
    public List<Appointment> list(@RequestParam(required = false) Long animalId,
                                  @RequestParam(required = false) AppointmentStatus status) {
        return service.list(animalId, status);
    }

    @GetMapping("/{id}")
    public Appointment get(@PathVariable Long id) {
        return service.get(id);
    }

    @PatchMapping("/{id}/reschedule")
    public Appointment reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest r) {
        return service.reschedule(id, r.dateTime());
    }

    @PatchMapping("/{id}/cancel")
    public Appointment cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @PatchMapping("/{id}/complete")
    public Appointment complete(@PathVariable Long id) {
        return service.complete(id);
    }
}
