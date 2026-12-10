package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.entities.Appointment;
import com.pawradise.vetcare.services.PostRescueCareService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vetcare/appointments")
@RequiredArgsConstructor
public class PostRescueCareController {

    private final PostRescueCareService service;

    @PostMapping("/from-rescue-mission/{missionId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment schedule(@PathVariable Long missionId) {
        return service.scheduleCare(missionId);
    }
}
