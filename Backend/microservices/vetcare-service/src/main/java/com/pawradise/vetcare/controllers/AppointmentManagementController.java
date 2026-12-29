package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Appointments", description = "Booking, follow-up and assignment")
public class AppointmentManagementController {

    private final AppointmentManagementService service;

    @Operation(summary = "Book an appointment (future date, 30-minute slot rule)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment book(@Valid @RequestBody BookAppointmentRequest r) {
        return service.book(r);
    }

    @Operation(summary = "List appointments, optionally by animal and status")
    @GetMapping
    public List<Appointment> list(@RequestParam(required = false) Long animalId,
                                  @RequestParam(required = false) AppointmentStatus status) {
        return service.list(animalId, status);
    }

    @Operation(summary = "Get an appointment by id")
    @GetMapping("/{id}")
    public Appointment get(@PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Move an active appointment to another date")
    @PatchMapping("/{id}/reschedule")
    public Appointment reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest r) {
        return service.reschedule(id, r.dateTime());
    }

    @Operation(summary = "Cancel an active appointment")
    @PatchMapping("/{id}/cancel")
    public Appointment cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @Operation(summary = "Mark an active appointment as completed")
    @PatchMapping("/{id}/complete")
    public Appointment complete(@PathVariable Long id) {
        return service.complete(id);
    }

    @Operation(summary = "Delete an appointment that has no consultation")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
