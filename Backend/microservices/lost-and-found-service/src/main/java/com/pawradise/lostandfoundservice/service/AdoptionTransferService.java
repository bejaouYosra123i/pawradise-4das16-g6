package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.dto.AdoptionTransferResult;
import com.pawradise.lostandfoundservice.dto.AnnonceAdoptionDto;
import com.pawradise.lostandfoundservice.dto.CreateAnnonceRequest;
import com.pawradise.lostandfoundservice.entity.AnimalMatch;
import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.entity.OwnershipClaim;
import com.pawradise.lostandfoundservice.enums.ClaimStatus;
import com.pawradise.lostandfoundservice.enums.MatchStatus;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.feignClient.AdoptionClient;
import com.pawradise.lostandfoundservice.repository.AnimalMatchRepository;
import com.pawradise.lostandfoundservice.repository.FoundReportRepository;
import com.pawradise.lostandfoundservice.repository.OwnershipClaimRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
public class AdoptionTransferService {

    private final FoundReportRepository foundReports;
    private final OwnershipClaimRepository claims;
    private final AnimalMatchRepository matches;
    private final AdoptionClient adoptionClient;

    @Value("${lostfound.adoption.holding-days:15}")
    private int holdingDays;

    @Value("${lostfound.adoption.shelter-id:LOST-FOUND}")
    private String shelterId;

    @Value("${lostfound.adoption.blocking-match-score:0.7}")
    private double blockingMatchScore;

    public AdoptionTransferService(FoundReportRepository foundReports,
                                   OwnershipClaimRepository claims,
                                   AnimalMatchRepository matches,
                                   AdoptionClient adoptionClient) {
        this.foundReports = foundReports;
        this.claims = claims;
        this.matches = matches;
        this.adoptionClient = adoptionClient;
    }

    @Transactional
    public AdoptionTransferResult transfer(Long foundReportId) {
        FoundReport report = foundReports.findById(foundReportId)
                .orElseThrow(() -> new NotFoundException("FoundReport " + foundReportId + " not found"));

        if (report.getStatus() != com.pawradise.lostandfoundservice.enums.CaseStatus.OPEN) {
            throw new IllegalStateException("Report must be OPEN to transfer (current: " + report.getStatus() + ")");
        }
        if (report.getAdoptionListingId() != null) {
            throw new IllegalStateException("Report already transferred to Adoption (listing " + report.getAdoptionListingId() + ")");
        }

        LocalDate since = report.getFoundDate() != null ? report.getFoundDate()
                : report.getOpenedAt().toLocalDate();
        long daysWaited = ChronoUnit.DAYS.between(since, LocalDate.now());
        if (daysWaited < holdingDays) {
            throw new IllegalStateException("Legal holding period not over: " + (holdingDays - daysWaited) + " days left");
        }

        boolean hasPendingOrAccepted = claims.findByReport_Id(foundReportId).stream()
                .anyMatch(c -> c.getStatus() == ClaimStatus.PENDING || c.getStatus() == ClaimStatus.ACCEPTED);
        if (hasPendingOrAccepted) {
            throw new IllegalStateException("Cannot transfer: there is a pending or accepted ownership claim");
        }

        boolean hasBlockingMatch = matches.findByLostReport_IdOrFoundReport_IdOrderByScoreDesc(foundReportId, foundReportId)
                .stream()
                .anyMatch(m -> m.getStatus() == MatchStatus.CONFIRMED
                        || (m.getStatus() == MatchStatus.SUGGESTED && m.getScore() >= blockingMatchScore));
        if (hasBlockingMatch) {
            throw new IllegalStateException("Cannot transfer: a likely owner is under review");
        }

        if (Boolean.TRUE.equals(report.getInjured()) && !Boolean.TRUE.equals(report.getRescueReferralSent())) {
            throw new IllegalStateException("Injured animal must be referred to Animal Rescue first");
        }

        String idAnimal = report.getAnimalId() != null
                ? String.valueOf(report.getAnimalId()) : "LF-" + foundReportId;

        String description = buildDescription(report, daysWaited);
        CreateAnnonceRequest request = new CreateAnnonceRequest(idAnimal, shelterId, description, true);

        AnnonceAdoptionDto annonce = adoptionClient.createAnnonce(request);
        if (annonce == null || annonce.id() == null) {
            throw new com.pawradise.lostandfoundservice.exception.ServiceUnavailableException("Adoption did not confirm listing creation");
        }

        report.setAdoptionListingId(annonce.id());
        foundReports.save(report);

        return new AdoptionTransferResult(foundReportId, annonce.id(), idAnimal, daysWaited, description);
    }

    private String buildDescription(FoundReport r, long daysWaited) {
        StringBuilder sb = new StringBuilder();
        if (r.getAnimalType() != null) sb.append(r.getAnimalType());
        if (r.getBreed() != null) sb.append(" ").append(r.getBreed());
        if (r.getColor() != null) sb.append(", ").append(r.getColor());
        if (r.getSize() != null) sb.append(", ").append(r.getSize());
        if (r.getDistinctiveMarks() != null) sb.append(". Marks: ").append(r.getDistinctiveMarks());
        sb.append(". Found");
        if (r.getCity() != null) sb.append(" in ").append(r.getCity());
        if (r.getFoundDate() != null) sb.append(" on ").append(r.getFoundDate());
        sb.append(". Not claimed after ").append(daysWaited).append(" days");
        sb.append(", Lost & Found report #").append(r.getId()).append(".");
        return sb.toString();
    }
}
