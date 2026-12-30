package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.dto.MedicalRecordDto;
import com.pawradise.lostandfoundservice.dto.UrgentLostReport;
import com.pawradise.lostandfoundservice.entity.LostReport;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.MedicalCheck;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.exception.ServiceUnavailableException;
import com.pawradise.lostandfoundservice.feignClient.VetCareClient;
import com.pawradise.lostandfoundservice.repository.LostReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class MedicalPriorityService {

    private static final Pattern DIABETES = Pattern.compile("diab[eè]t|insulin", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPILEPSY = Pattern.compile("epilep|seizure|convuls", Pattern.CASE_INSENSITIVE);
    private static final Pattern ADDISON = Pattern.compile("addison", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEART = Pattern.compile("heart|cardia|c[oœ]ur", Pattern.CASE_INSENSITIVE);
    private static final Pattern KIDNEY = Pattern.compile("kidney|renal|r[eé]nal", Pattern.CASE_INSENSITIVE);
    private static final Pattern ASTHMA = Pattern.compile("asthm", Pattern.CASE_INSENSITIVE);
    private static final Pattern NONE_PATTERN = Pattern.compile("^(none|aucun[e]?|n/a|\\s*)$", Pattern.CASE_INSENSITIVE);

    private final VetCareClient vetCareClient;
    private final LostReportRepository repository;

    public MedicalPriorityService(VetCareClient vetCareClient, LostReportRepository repository) {
        this.vetCareClient = vetCareClient;
        this.repository = repository;
    }

    @Transactional
    public LostReport evaluate(LostReport report) {
        report.setMedicalAlert(null);
        report.setCriticalWindowHours(null);
        report.setMedicalDeadline(null);
        if (report.getAnimalId() == null) {
            report.setMedicalCheck(MedicalCheck.NOT_IDENTIFIED);
            report.setMedicalPriority(false);
            return repository.save(report);
        }

        MedicalRecordDto record;
        try {
            record = vetCareClient.getMedicalRecord(report.getAnimalId());
        } catch (ServiceUnavailableException e) {
            report.setMedicalCheck(MedicalCheck.VETCARE_UNAVAILABLE);
            report.setMedicalPriority(false);
            return repository.save(report);
        }

        // dismiss404 returns null when VetCare has no record for this animal
        if (record == null) {
            report.setMedicalCheck(MedicalCheck.NO_RECORD);
            report.setMedicalPriority(false);
            return repository.save(report);
        }

        String conditions = record.chronicConditions() != null ? record.chronicConditions() : "";
        String allergies = record.allergies() != null ? record.allergies() : "";

        if (NONE_PATTERN.matcher(conditions.trim()).matches()) {
            report.setMedicalCheck(MedicalCheck.NO_CONDITION);
            report.setMedicalPriority(false);
            report.setMedicalAlert(null);
            report.setCriticalWindowHours(null);
            report.setMedicalDeadline(null);
            return repository.save(report);
        }

        int windowHours = criticalWindowHours(conditions);
        StringBuilder alert = new StringBuilder();
        alert.append(conditions);
        if (!NONE_PATTERN.matcher(allergies.trim()).matches() && !allergies.isBlank()) {
            alert.append(". Allergic to ").append(allergies).append(": do not feed it, give water only.");
        }

        report.setMedicalCheck(MedicalCheck.PRIORITY);
        report.setMedicalPriority(true);
        report.setMedicalAlert(alert.toString());
        report.setCriticalWindowHours(windowHours);
        LocalDateTime base = report.getOpenedAt() != null ? report.getOpenedAt() : LocalDateTime.now();
        report.setMedicalDeadline(base.plusHours(windowHours));
        return repository.save(report);
    }

    @Transactional
    public LostReport runCheck(Long id) {
        LostReport report = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("LostReport " + id + " not found"));
        CaseAccess.owner(report.getReporterId());
        if (report.isFinished()) {
            throw new IllegalStateException("Report " + id + " is already " + report.getStatus());
        }
        return evaluate(report);
    }

    @Transactional(readOnly = true)
    public List<UrgentLostReport> findUrgent() {
        List<LostReport> reports = repository.findByMedicalPriorityTrueAndStatusInOrderByMedicalDeadlineAsc(
                List.of(CaseStatus.OPEN, CaseStatus.MATCHED));
        LocalDateTime now = LocalDateTime.now();
        return reports.stream()
                .map(r -> {
                    long hoursLeft = r.getMedicalDeadline() != null
                            ? ChronoUnit.HOURS.between(now, r.getMedicalDeadline()) : 0;
                    return new UrgentLostReport(r, hoursLeft, hoursLeft < 0);
                })
                .toList();
    }

    static int criticalWindowHours(String conditions) {
        String lower = conditions.toLowerCase(Locale.ROOT);
        if (DIABETES.matcher(lower).find() || EPILEPSY.matcher(lower).find() || ADDISON.matcher(lower).find()) {
            return 24;
        }
        if (HEART.matcher(lower).find() || KIDNEY.matcher(lower).find() || ASTHMA.matcher(lower).find()) {
            return 48;
        }
        return 72;
    }
}
