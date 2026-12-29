package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.entity.Evidence;
import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.entity.OwnershipClaim;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.ClaimStatus;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.feignClient.AdoptionClient;
import com.pawradise.lostandfoundservice.repository.OwnershipClaimRepository;
import com.pawradise.lostandfoundservice.repository.ReportRepository;
import com.pawradise.lostandfoundservice.util.Coordinates;
import com.pawradise.lostandfoundservice.dto.AnnonceAdoptionDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class OwnershipClaimService {

    private static final Logger log = LoggerFactory.getLogger(OwnershipClaimService.class);

    private final OwnershipClaimRepository claims;
    private final ReportRepository reports;
    private final AdoptionClient adoptionClient;

    public OwnershipClaimService(OwnershipClaimRepository claims, ReportRepository reports,
                                 AdoptionClient adoptionClient) {
        this.claims = claims;
        this.reports = reports;
        this.adoptionClient = adoptionClient;
    }

    /**
     * POST /api/reports/{id}/claims -> 201, 400, 404, 409
     * Someone says "this found animal is mine". The body must contain at least one evidence (UML 1..*).
     */
    @Transactional
    public OwnershipClaim create(Long reportId, OwnershipClaim data) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new NotFoundException("Report " + reportId + " not found"));

        data.setClaimantId(CaseAccess.subject());
        if (report.getStatus() == CaseStatus.CLAIMED) throw new IllegalStateException("An owner was already accepted");
        Coordinates.validate(data.getLatitude(), data.getLongitude());
        if (data.getEvidences() == null || data.getEvidences().isEmpty()) {
            throw new IllegalArgumentException("At least one evidence is required (evidences: [{type, fileUrl}])");
        }
        data.getEvidences().forEach(EvidenceService::validate);

        if (!(report instanceof FoundReport)) {
            throw new IllegalStateException("Ownership claims can only be made on a FOUND report");
        }
        if (report.isFinished()) {
            throw new IllegalStateException("Report " + reportId + " is already " + report.getStatus());
        }
        if (claims.existsByReport_IdAndClaimantIdAndStatus(reportId, data.getClaimantId(), ClaimStatus.PENDING)) {
            throw new IllegalStateException("Claimant " + data.getClaimantId() + " already has a pending claim on this report");
        }

        List<Evidence> sent = new ArrayList<>(data.getEvidences());
        data.setEvidences(new ArrayList<>());
        for (Evidence e : sent) {
            e.setId(null);
            data.addEvidence(e);
        }
        data.setId(null);
        data.setStatus(ClaimStatus.PENDING);
        data.setCreatedAt(null);
        data.setVerificationScore(null);
        data.setVerificationDecision(null);
        data.setVerifiedAt(null);
        data.setVerificationNotes(null);
        data.setReport(report);
        return claims.save(data);
    }

    @Transactional(readOnly = true)
    public List<OwnershipClaim> findByReport(Long reportId) {
        if (!reports.existsById(reportId)) {
            throw new NotFoundException("Report " + reportId + " not found");
        }
        var rows = claims.findByReport_Id(reportId);
        if (CaseAccess.staff()) return rows;
        String subject = CaseAccess.subject();
        return rows.stream().filter(c -> subject.equals(c.getClaimantId())).toList();
    }

    @Transactional(readOnly = true)
    public OwnershipClaim findById(Long id) {
        OwnershipClaim claim = claims.findById(id)
                .orElseThrow(() -> new NotFoundException("Claim " + id + " not found"));
        CaseAccess.owner(claim.getClaimantId());
        return claim;
    }

    /** Only a PENDING claim can be edited (message / position). Evidences have their own endpoints. */
    @Transactional
    public OwnershipClaim update(Long id, OwnershipClaim data) {
        OwnershipClaim existing = findById(id);
        CaseAccess.active(existing.getReport());
        existing.requirePending();

        if (existing.getVerifiedAt() != null) {
            boolean declaredChanged =
                    !equalsNullSafe(data.getDeclaredBloodType(), existing.getDeclaredBloodType())
                    || !equalsNullSafe(data.getDeclaredAllergies(), existing.getDeclaredAllergies())
                    || !equalsNullSafe(data.getDeclaredConditions(), existing.getDeclaredConditions());
            if (declaredChanged) {
                throw new IllegalStateException("Cannot change declared fields after verification has run");
            }
        } else {
            existing.setDeclaredBloodType(data.getDeclaredBloodType());
            existing.setDeclaredAllergies(data.getDeclaredAllergies());
            existing.setDeclaredConditions(data.getDeclaredConditions());
        }

        Coordinates.validate(data.getLatitude(), data.getLongitude());
        existing.setMessage(data.getMessage());
        existing.setLatitude(data.getLatitude());
        existing.setLongitude(data.getLongitude());
        return claims.save(existing);
    }

    private static boolean equalsNullSafe(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }

    /** An ACCEPTED claim is part of the case history and cannot be deleted. */
    @Transactional
    public void delete(Long id) {
        OwnershipClaim claim = findById(id);
        CaseAccess.active(claim.getReport());
        if (claim.getStatus() == ClaimStatus.ACCEPTED) {
            throw new IllegalStateException("An accepted claim cannot be deleted");
        }
        claims.delete(claim);
    }

    /** Accepting a claim marks the report CLAIMED and rejects the other pending claims. */
    @Transactional
    public OwnershipClaim accept(Long id) {
        OwnershipClaim claim = findById(id);
        CaseAccess.active(claim.getReport());
        Report report = claim.getReport();
        if (report.getStatus() == CaseStatus.CLAIMED) throw new IllegalStateException("An owner was already accepted");
        claim.accept();
        report.setStatus(CaseStatus.CLAIMED);

        // Withdraw the adoption listing if one exists (dismiss404 returns null if already gone)
        if (report.getAdoptionListingId() != null) {
            AnnonceAdoptionDto closed = adoptionClient.cloturerAnnonce(report.getAdoptionListingId());
            if (closed == null) {
                log.info("Adoption listing {} already closed or not found", report.getAdoptionListingId());
            }
            // ServiceUnavailableException from fallback propagates as 503: accept fails so the
            // animal cannot be both returned and adoptable
        }

        for (OwnershipClaim other : claims.findByReport_IdAndStatus(report.getId(), ClaimStatus.PENDING)) {
            if (!other.getId().equals(claim.getId())) {
                other.reject();
            }
        }
        return claims.save(claim);
    }

    @Transactional
    public OwnershipClaim reject(Long id) {
        OwnershipClaim claim = findById(id);
        CaseAccess.active(claim.getReport());
        claim.reject();
        return claims.save(claim);
    }
}
