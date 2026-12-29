package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.dto.HandoverResult;
import com.pawradise.lostandfoundservice.dto.RescueMissionDto;
import com.pawradise.lostandfoundservice.dto.RescueRequestResponseDto;
import com.pawradise.lostandfoundservice.dto.VaccinationStatusDto;
import com.pawradise.lostandfoundservice.entity.AnimalMatch;
import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.ClosureReason;
import com.pawradise.lostandfoundservice.enums.HandoverDecision;
import com.pawradise.lostandfoundservice.enums.MatchStatus;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.exception.ServiceUnavailableException;
import com.pawradise.lostandfoundservice.feignClient.AnimalRescueClient;
import com.pawradise.lostandfoundservice.feignClient.VetCareClient;
import com.pawradise.lostandfoundservice.repository.AnimalMatchRepository;
import com.pawradise.lostandfoundservice.repository.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class HandoverService {

    private static final Set<String> ACTIVE_MISSION = Set.of("PROPOSED", "ASSIGNED", "ON_SITE");

    private final ReportRepository reports;
    private final AnimalMatchRepository matchRepository;
    private final VetCareClient vetCareClient;
    private final AnimalRescueClient rescueClient;
    private final AnimalIdentityResolver animalIdentityResolver;

    public HandoverService(ReportRepository reports, AnimalMatchRepository matchRepository,
                           VetCareClient vetCareClient, AnimalRescueClient rescueClient,
                           AnimalIdentityResolver animalIdentityResolver) {
        this.reports = reports;
        this.matchRepository = matchRepository;
        this.vetCareClient = vetCareClient;
        this.rescueClient = rescueClient;
        this.animalIdentityResolver = animalIdentityResolver;
    }

    @Transactional
    public HandoverResult evaluate(Long reportId) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new NotFoundException("Report " + reportId + " not found"));

        boolean claimed = report.getStatus() == CaseStatus.CLAIMED;
        AnimalMatch match = matchRepository.findByLostReport_IdOrFoundReport_Id(reportId, reportId).stream()
                .filter(m -> m.getStatus() == MatchStatus.CONFIRMED).findFirst().orElse(null);
        boolean matchedWithConfirm = report.getStatus() == CaseStatus.MATCHED && match != null;
        if (!claimed && !matchedWithConfirm) {
            throw new IllegalStateException(
                    "Handover requires CLAIMED status or MATCHED with a CONFIRMED match (current: " + report.getStatus() + ")");
        }

        Long animalId = animalIdentityResolver.resolve(report);
        List<String> conditions = new ArrayList<>();
        List<String> blockers = new ArrayList<>();
        boolean vetMandatory = false;

        FoundReport found = report instanceof FoundReport fr ? fr : match == null ? null : match.getFoundReport();
        boolean referredToRescue = found != null && Boolean.TRUE.equals(found.getRescueReferralSent());

        // --- No animalId handling ---
        if (animalId == null) {
            if (referredToRescue) {
                blockers.add("Cannot be identified at Animal Rescue — set animalId first");
            } else {
                conditions.add("Identity to be checked on site");
            }
        }

        // --- Animal Rescue check (only if animalId is known) ---
        if (animalId != null) {
            try {
                List<RescueRequestResponseDto> allRequests = rescueClient.getRequests(null);
                List<RescueRequestResponseDto> requests = allRequests.stream()
                        .filter(r -> referredToRescue ? found.getId().equals(r.sourceReportId()) : animalId.equals(r.animalId()))
                        .filter(r -> !"DISCARDED".equalsIgnoreCase(r.status()))
                        .sorted(Comparator.comparing(RescueRequestResponseDto::reportedAt,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();

                if (referredToRescue && requests.isEmpty()) {
                    blockers.add("Waiting for Animal Rescue to confirm the referral");
                }
                if (!requests.isEmpty()) {
                    RescueRequestResponseDto latest = requests.get(0);

                    if (referredToRescue && latest.animalId() != null && !animalId.equals(latest.animalId())) {
                        blockers.add("Rescue request belongs to a different animal");
                    }
                    if ("PENDING".equalsIgnoreCase(latest.status())) {
                        blockers.add("Rescue request " + latest.id() + " is PENDING");
                    } else if ("MISSION_CREATED".equalsIgnoreCase(latest.status())) {
                        List<RescueMissionDto> allMissions = rescueClient.getMissions(null);
                        List<RescueMissionDto> missions = allMissions.stream()
                                .filter(m -> latest.id().equals(m.requestId()))
                                .toList();

                        boolean hasActiveMission = missions.stream()
                                .anyMatch(m -> ACTIVE_MISSION.contains(m.status() != null ? m.status().toUpperCase() : ""));
                        if (hasActiveMission) {
                            RescueMissionDto active = missions.stream()
                                    .filter(m -> ACTIVE_MISSION.contains(m.status() != null ? m.status().toUpperCase() : ""))
                                    .findFirst().orElseThrow();
                            blockers.add("Rescue mission " + active.missionCode() + " in progress (" + active.status() + ")");
                        } else {
                            RescueMissionDto completed = missions.stream()
                                    .filter(m -> "COMPLETED".equalsIgnoreCase(m.status()))
                                    .findFirst().orElse(null);

                            if (completed == null || completed.outcome() == null) {
                                blockers.add("Rescue mission has no recorded outcome");
                            } else {
                                switch (completed.outcome().toUpperCase()) {
                                    case "ANIMAL_SECURED" -> {} // OK
                                    case "REFERRED_TO_VET" -> vetMandatory = true;
                                    case "TRANSFERRED_TO_SHELTER" ->
                                            conditions.add("Pick the animal up at the shelter");
                                    case "ANIMAL_NOT_FOUND" ->
                                            blockers.add("Animal not found by rescue team");
                                    default ->
                                            blockers.add("Unknown rescue outcome: " + completed.outcome());
                                }
                            }
                        }
                    }
                    if (!Set.of("PENDING", "MISSION_CREATED", "CLOSED").contains(
                            String.valueOf(latest.status()).toUpperCase(java.util.Locale.ROOT))) {
                        blockers.add("Animal Rescue has not confirmed a final outcome");
                    }
                }
            } catch (ServiceUnavailableException e) {
                blockers.add("Animal Rescue unavailable — cannot verify, try again later");
            }
        }

        // --- VetCare: vaccination status ---
        if (animalId != null) {
            try {
                VaccinationStatusDto vaccination = vetCareClient.getVaccinationStatus(animalId);
                if (vaccination == null) {
                    // dismiss404 → null means no record
                    if (vetMandatory) {
                        blockers.add("Vet examination not recorded");
                    } else {
                        conditions.add("No vaccination record — recommend a vet check before handover");
                    }
                } else if (!vaccination.upToDate()) {
                    if (vaccination.overdueVaccines() != null && !vaccination.overdueVaccines().isEmpty()) {
                        conditions.add("Vaccine overdue: " + String.join(", ", vaccination.overdueVaccines())
                                + ", vet visit required within 7 days");
                    } else {
                        // VetCare says "not up to date" without naming a vaccine: no vaccination recorded yet
                        conditions.add("No vaccination recorded, vet visit required within 7 days");
                    }
                }
            } catch (ServiceUnavailableException e) {
                blockers.add("VetCare unavailable — cannot verify vaccination status");
            }
        }

        HandoverDecision decision;
        if (!blockers.isEmpty()) {
            decision = HandoverDecision.BLOCKED;
        } else if (!conditions.isEmpty()) {
            decision = HandoverDecision.READY_WITH_CONDITIONS;
        } else {
            decision = HandoverDecision.READY;
        }

        if (decision == HandoverDecision.READY || decision == HandoverDecision.READY_WITH_CONDITIONS) {
            report.close();
            report.setStatus(CaseStatus.RECOVERED);
            report.setClosureReason(ClosureReason.RETURNED_TO_OWNER);
            if (!conditions.isEmpty()) {
                report.setClosureNote(String.join("; ", conditions));
            }
            reports.save(report);
            if (match != null) {
                Report other = report instanceof FoundReport ? match.getLostReport() : match.getFoundReport();
                if (!other.isFinished()) {
                    other.close();
                    other.setStatus(CaseStatus.RECOVERED);
                    other.setClosureReason(ClosureReason.RETURNED_TO_OWNER);
                    other.setClosureNote(report.getClosureNote());
                    reports.save(other);
                }
            }
        }

        return new HandoverResult(reportId, decision, conditions, blockers);
    }
}
