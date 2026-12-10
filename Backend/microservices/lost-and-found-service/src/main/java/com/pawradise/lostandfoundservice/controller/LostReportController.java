package com.pawradise.lostandfoundservice.controller;

import com.pawradise.lostandfoundservice.dto.UrgentLostReport;
import com.pawradise.lostandfoundservice.entity.LostReport;
import com.pawradise.lostandfoundservice.service.LostReportService;
import com.pawradise.lostandfoundservice.service.MedicalPriorityService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lost-reports")
public class LostReportController {

    private final LostReportService service;
    private final MedicalPriorityService medicalPriorityService;

    public LostReportController(LostReportService service, MedicalPriorityService medicalPriorityService) {
        this.service = service;
        this.medicalPriorityService = medicalPriorityService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LostReport create(@RequestBody LostReport report) {
        return service.create(report);
    }

    @GetMapping
    public List<LostReport> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public LostReport findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public LostReport update(@PathVariable Long id, @RequestBody LostReport report) {
        return service.update(id, report);
    }

    @PostMapping("/{id}/medical-check")
    public LostReport medicalCheck(@PathVariable Long id) {
        return medicalPriorityService.runCheck(id);
    }

    @GetMapping("/urgent")
    public List<UrgentLostReport> urgent() {
        return medicalPriorityService.findUrgent();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}