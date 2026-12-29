package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.Evidence;
import com.pawradise.lostandfoundservice.entity.LostReport;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.entity.Sighting;
import com.pawradise.lostandfoundservice.event.HotzoneAlertEvent;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.repository.ReportRepository;
import com.pawradise.lostandfoundservice.repository.SightingRepository;
import com.pawradise.lostandfoundservice.util.Coordinates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class SightingService {

    private static final Logger log = LoggerFactory.getLogger(SightingService.class);

    private final SightingRepository sightings;
    private final ReportRepository reports;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${lostfound.hotzone.min-sightings:3}")
    private int minSightings;

    @Value("${lostfound.hotzone.window-hours:24}")
    private int hotzoneHours;

    @Value("${lostfound.hotzone.radius-km:2.0}")
    private double hotzoneRadiusKm;

    @Value("${lostfound.hotzone.alert-cooldown-hours:12}")
    private int cooldownHours;

    public SightingService(SightingRepository sightings, ReportRepository reports,
                           ApplicationEventPublisher eventPublisher) {
        this.sightings = sightings;
        this.reports = reports;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Sighting create(Long reportId, Sighting data) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new NotFoundException("Report " + reportId + " not found"));
        CaseAccess.active(report);
        data.setObserverId(CaseAccess.subject());
        validate(data);

        List<Evidence> sent = data.getEvidences() != null ? new ArrayList<>(data.getEvidences()) : List.of();
        data.setEvidences(new ArrayList<>());
        for (Evidence e : sent) {
            EvidenceService.validate(e);
            e.setId(null);
            data.addEvidence(e);
        }

        data.setId(null);
        data.setReport(report);
        Sighting saved = sightings.save(data);
        checkHotzone(report);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Sighting> findByReport(Long reportId) {
        if (!reports.existsById(reportId)) {
            throw new NotFoundException("Report " + reportId + " not found");
        }
        return sightings.findByReport_IdOrderBySeenAtDesc(reportId);
    }

    @Transactional(readOnly = true)
    public Sighting findById(Long id) {
        return sightings.findById(id)
                .orElseThrow(() -> new NotFoundException("Sighting " + id + " not found"));
    }

    @Transactional
    public Sighting update(Long id, Sighting data) {
        Sighting existing = findById(id);
        CaseAccess.owner(existing.getObserverId());
        CaseAccess.active(existing.getReport());
        data.setObserverId(existing.getObserverId());
        validate(data);
        if (data.getSeenAt() != null) {
            existing.setSeenAt(data.getSeenAt());
        }
        existing.setLatitude(data.getLatitude());
        existing.setLongitude(data.getLongitude());
        existing.setComment(data.getComment());
        return sightings.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        Sighting sighting = findById(id);
        CaseAccess.owner(sighting.getObserverId());
        CaseAccess.active(sighting.getReport());
        sightings.delete(sighting);
    }

    private void checkHotzone(Report report) {
        if (!(report instanceof LostReport lost)) return;
        if (lost.isFinished()) return;

        LocalDateTime since = LocalDateTime.now().minusHours(hotzoneHours);
        List<Sighting> recent = sightings.findByReport_IdAndSeenAtAfterAndLatitudeIsNotNull(
                report.getId(), since);

        if (recent.size() < minSightings) return;

        if (lost.getLastHotzoneAlertAt() != null
                && lost.getLastHotzoneAlertAt().isAfter(LocalDateTime.now().minusHours(cooldownHours))) {
            return;
        }

        // Find the largest cluster: for each sighting, count neighbors within radius-km
        List<Sighting> bestCluster = List.of();
        for (Sighting seed : recent) {
            List<Sighting> cluster = new ArrayList<>();
            for (Sighting other : recent) {
                double dist = Coordinates.distanceKm(
                        seed.getLatitude(), seed.getLongitude(),
                        other.getLatitude(), other.getLongitude());
                if (dist <= hotzoneRadiusKm) {
                    cluster.add(other);
                }
            }
            if (cluster.size() > bestCluster.size()) {
                bestCluster = cluster;
            }
        }

        if (bestCluster.size() < minSightings) return;

        double avgLat = bestCluster.stream().mapToDouble(Sighting::getLatitude).average().orElse(0);
        double avgLng = bestCluster.stream().mapToDouble(Sighting::getLongitude).average().orElse(0);
        double maxDist = bestCluster.stream()
                .mapToDouble(s -> Coordinates.distanceKm(avgLat, avgLng, s.getLatitude(), s.getLongitude()))
                .max().orElse(0);

        lost.setLastHotzoneAlertAt(LocalDateTime.now());
        reports.save(lost);

        LocalDateTime firstSeenAt = bestCluster.stream()
                .map(Sighting::getSeenAt)
                .filter(t -> t != null)
                .min(Comparator.naturalOrder())
                .orElse(null);
        LocalDateTime lastSeenAt = bestCluster.stream()
                .map(Sighting::getSeenAt)
                .filter(t -> t != null)
                .max(Comparator.naturalOrder())
                .orElse(null);

        eventPublisher.publishEvent(new HotzoneAlertEvent(
                report.getId(),
                lost.getPetName(),
                lost.getAnimalType(),
                lost.getBreed(),
                lost.getColor(),
                lost.getSize(),
                lost.getDistinctiveMarks(),
                lost.getPhotoUrl(),
                avgLat, avgLng, maxDist,
                bestCluster.size(),
                firstSeenAt, lastSeenAt,
                Boolean.TRUE.equals(lost.getMedicalPriority()),
                lost.getMedicalAlert(),
                lost.getReporterId()));
        log.info("Hotzone detected for report {}: {} sightings within {} km",
                report.getId(), bestCluster.size(), maxDist);
    }

    private void validate(Sighting data) {
        if (data.getObserverId() == null || data.getObserverId().isBlank()) {
            throw new IllegalArgumentException("observerId is required");
        }
        if (data.getSeenAt() != null && data.getSeenAt().isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new IllegalArgumentException("seenAt cannot be in the future");
        }
        Coordinates.validate(data.getLatitude(), data.getLongitude());
    }
}
