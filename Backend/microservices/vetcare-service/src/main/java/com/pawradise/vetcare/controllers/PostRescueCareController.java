package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.dto.AppointmentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.services.PostRescueCareService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare/appointments")
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Booking, follow-up and assignment")
public class PostRescueCareController {

    private final PostRescueCareService service;

    @Operation(summary = "Schedule the check-up after a completed rescue mission")
    @PostMapping("/from-rescue-mission/{missionId}")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse schedule(@PathVariable Long missionId) {
        return AppointmentResponse.from(service.scheduleCare(missionId));
    }
}
