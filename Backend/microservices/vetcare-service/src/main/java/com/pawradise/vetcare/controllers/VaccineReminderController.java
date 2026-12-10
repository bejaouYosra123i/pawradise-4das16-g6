package com.pawradise.vetcare.controllers;

import com.pawradise.vetcare.services.VaccineReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/vetcare/vaccine-reminders")
@RequiredArgsConstructor
public class VaccineReminderController {

    private final VaccineReminderService service;

    /** Manual trigger, handy for demos (the real job runs daily at 08:00) */
    @PostMapping("/run")
    public Map<String, Integer> run(@RequestParam(defaultValue = "false") boolean force) {
        return Map.of("remindersPublished", service.publishReminders(force));
    }
}
