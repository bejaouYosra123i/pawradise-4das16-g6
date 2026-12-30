package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.event.RescueReferralEvent;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.repository.FoundReportRepository;
import com.pawradise.lostandfoundservice.util.Coordinates;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class FoundReportService {

    private static final Pattern SEVERE_KEYWORDS = Pattern.compile(
            "bleeding|saign|fracture|cass|hit by car|voiture|renvers|unconscious|inconscient|breathing|respir",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern YOUNG_KEYWORDS = Pattern.compile(
            "puppy|chiot|kitten|chaton",
            Pattern.CASE_INSENSITIVE);

    private final FoundReportRepository repository;
    private final ReportCleanup cleanup;
    private final ApplicationEventPublisher eventPublisher;

    public FoundReportService(FoundReportRepository repository, ReportCleanup cleanup,
                              ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.cleanup = cleanup;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public FoundReport create(FoundReport report) {
        CaseAccess.initialize(report);
        validate(report);
        report.setId(null);
        report.setStatus(null);
        report.setOpenedAt(null);
        report.setClosedAt(null);
        report.setRescueReferralSent(false);
        if (report.getInjured() == null) {
            report.setInjured(false);
        }
        return repository.save(report);
    }

    @Transactional(readOnly = true)
    public List<FoundReport> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public FoundReport findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("FoundReport " + id + " not found"));
    }

    @Transactional
    public FoundReport update(Long id, FoundReport data) {
        FoundReport existing = findById(id);
        CaseAccess.manage(existing);
        validate(data);
        existing.setFoundDate(data.getFoundDate());
        if (existing.getAnimalId() != null && Boolean.TRUE.equals(existing.getRescueReferralSent())
                && !java.util.Objects.equals(existing.getAnimalId(), data.getAnimalId())) {
            throw new IllegalStateException("Cannot change the animal linked to a rescue referral");
        }
        existing.setAnimalId(data.getAnimalId());
        existing.setInjured(data.getInjured() != null ? data.getInjured() : false);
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
        return repository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        FoundReport report = findById(id);
        cleanup.deleteChildrenOf(id);
        repository.delete(report);
    }

    @Transactional
    public FoundReport requestRescue(Long id) {
        FoundReport report = findById(id);
        CaseAccess.manage(report);
        report.requestRescue();
        FoundReport saved = repository.save(report);

        int urgencyScore = computeUrgencyScore(saved);
        String urgencyLevel = urgencyScore >= 80 ? "CRITICAL" : "HIGH";
        List<String> urgencyReasons = computeUrgencyReasons(saved);
        String locationAddress = buildLocationAddress(saved);

        eventPublisher.publishEvent(new RescueReferralEvent(
                saved.getId(),
                saved.getAnimalId(),
                saved.getAnimalType(),
                saved.getReporterId(),
                null,
                saved.getDescription(),
                saved.getPhotoUrl(),
                locationAddress,
                urgencyLevel,
                urgencyScore,
                urgencyReasons,
                saved.getLatitude(),
                saved.getLongitude(),
                saved.getFoundDate(),
                saved.getId(),
                saved.getBreed(),
                saved.getColor(),
                saved.getCity(),
                saved.getInjured(),
                LocalDateTime.now()));
        return saved;
    }

    static int computeUrgencyScore(FoundReport report) {
        int score = 60;
        String desc = report.getDescription() != null ? report.getDescription() : "";
        String type = report.getAnimalType() != null ? report.getAnimalType() : "";
        String combined = desc + " " + type;

        if (SEVERE_KEYWORDS.matcher(combined).find()) score += 25;
        if (report.getFoundDate() != null && report.getFoundDate().isBefore(LocalDate.now())) score += 10;
        LocalTime now = LocalTime.now();
        if (now.isAfter(LocalTime.of(20, 0)) || now.isBefore(LocalTime.of(6, 0))) score += 10;
        if (YOUNG_KEYWORDS.matcher(combined).find()) score += 10;
        return score;
    }

    static List<String> computeUrgencyReasons(FoundReport report) {
        List<String> reasons = new ArrayList<>();
        reasons.add("injured animal (base 60)");
        String desc = report.getDescription() != null ? report.getDescription() : "";
        String type = report.getAnimalType() != null ? report.getAnimalType() : "";
        String combined = desc + " " + type;

        if (SEVERE_KEYWORDS.matcher(combined).find()) reasons.add("severe injury keywords (+25)");
        if (report.getFoundDate() != null && report.getFoundDate().isBefore(LocalDate.now())) reasons.add("found more than 1 day ago (+10)");
        LocalTime now = LocalTime.now();
        if (now.isAfter(LocalTime.of(20, 0)) || now.isBefore(LocalTime.of(6, 0))) reasons.add("nighttime 20:00-06:00 (+10)");
        if (YOUNG_KEYWORDS.matcher(combined).find()) reasons.add("young animal (+10)");
        return reasons;
    }

    private static String buildLocationAddress(FoundReport report) {
        StringBuilder sb = new StringBuilder();
        if (report.getCity() != null && !report.getCity().isBlank()) {
            sb.append(report.getCity());
        }
        if (report.getLatitude() != null && report.getLongitude() != null) {
            if (!sb.isEmpty()) sb.append(" ");
            sb.append("(").append(report.getLatitude()).append(", ").append(report.getLongitude()).append(")");
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    private void validate(FoundReport report) {
        if (report.getAnimalType() == null || report.getAnimalType().isBlank()) {
            throw new IllegalArgumentException("animalType is required");
        }
        Coordinates.validate(report.getLatitude(), report.getLongitude());
    }
}
