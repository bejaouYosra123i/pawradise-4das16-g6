package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.LostReport;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.repository.LostReportRepository;
import com.pawradise.lostandfoundservice.util.Coordinates;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LostReportService {

    private final LostReportRepository repository;
    private final ReportCleanup cleanup;
    private final MedicalPriorityService medicalPriorityService;

    public LostReportService(LostReportRepository repository, ReportCleanup cleanup,
                             MedicalPriorityService medicalPriorityService) {
        this.repository = repository;
        this.cleanup = cleanup;
        this.medicalPriorityService = medicalPriorityService;
    }

    @Transactional
    public LostReport create(LostReport report) {
        CaseAccess.initialize(report);
        validate(report);
        report.setId(null);        // never trust an id sent by the client on creation
        report.setStatus(null);    // always starts OPEN (see Report.onCreate)
        report.setOpenedAt(null);
        report.setClosedAt(null);
        report.setMedicalPriority(null);
        report.setMedicalCheck(null);
        report.setMedicalAlert(null);
        report.setCriticalWindowHours(null);
        report.setMedicalDeadline(null);
        report.setLastHotzoneAlertAt(null);
        LostReport saved = repository.save(report);
        // S1: always evaluated; without animalId the result is NOT_IDENTIFIED
        return medicalPriorityService.evaluate(saved);
    }

    @Transactional(readOnly = true)
    public List<LostReport> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public LostReport findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("LostReport " + id + " not found"));
    }

    @Transactional
    public LostReport update(Long id, LostReport data) {
        LostReport existing = findById(id);
        CaseAccess.manage(existing);
        validate(data);
        existing.setPetName(data.getPetName());
        existing.setLostDate(data.getLostDate());
        existing.setAnimalType(data.getAnimalType());
        existing.setBreed(data.getBreed());
        existing.setColor(data.getColor());
        existing.setSize(data.getSize());
        existing.setDistinctiveMarks(data.getDistinctiveMarks());
        existing.setDescription(data.getDescription());
        existing.setPhotoUrl(data.getPhotoUrl());
        existing.setCity(data.getCity());
        existing.setLatitude(data.getLatitude());
        existing.setLongitude(data.getLongitude());
        boolean animalIdChanged = !java.util.Objects.equals(data.getAnimalId(), existing.getAnimalId());
        existing.setAnimalId(data.getAnimalId());
        LostReport saved = repository.save(existing);
        if (animalIdChanged) {
            medicalPriorityService.evaluate(saved);
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        LostReport report = findById(id);
        cleanup.deleteChildrenOf(id);
        repository.delete(report);
    }

    private void validate(LostReport report) {
        if (report.getAnimalType() == null || report.getAnimalType().isBlank()) {
            throw new IllegalArgumentException("animalType is required");
        }
        Coordinates.validate(report.getLatitude(), report.getLongitude());
    }
}
