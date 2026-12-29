package com.pawradise.vetcare.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pawradise.vetcare.services.VaccineReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/vetcare/vaccine-reminders")
@RequiredArgsConstructor
@Tag(name = "Vaccine reminders", description = "Overdue vaccine events")
public class VaccineReminderController {

    private final VaccineReminderService service;

    /** Manual trigger, handy for demos (the real job runs daily at 08:00) */
    @Operation(summary = "Publish reminders for overdue vaccines now")
    @PostMapping("/run")
    public Map<String, Integer> run(@RequestParam(defaultValue = "false") boolean force) {
        return Map.of("remindersPublished", service.publishReminders(force));
    }
}
