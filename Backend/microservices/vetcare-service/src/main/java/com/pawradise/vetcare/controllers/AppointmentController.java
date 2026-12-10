package com.pawradise.vetcare.controllers;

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
public class AppointmentController {

    private final AppointmentService service;

    @PostMapping("/from-rescue-request")
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment bookFromRescueRequest(@Valid @RequestBody AppointmentRequest r) {
        return service.bookFromRescueRequest(r);
    }
}
