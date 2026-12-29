package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.AppointmentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.dto.AppointmentRequest;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.services.AppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare/appointments")
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Booking, follow-up and assignment")
public class AppointmentController {

    private final AppointmentService service;

    @Operation(summary = "Book an appointment from a rescue request; urgent requests are booked within one hour")
    @PostMapping("/from-rescue-request")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse bookFromRescueRequest(@Valid @RequestBody AppointmentRequest r) {
        return AppointmentResponse.from(service.bookFromRescueRequest(r));
    }
}
