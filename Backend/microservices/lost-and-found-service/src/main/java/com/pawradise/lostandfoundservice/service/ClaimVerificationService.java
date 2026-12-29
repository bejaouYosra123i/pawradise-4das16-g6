package com.pawradise.lostandfoundservice.service;

import com.pawradise.lostandfoundservice.dto.AnnonceAdoptionDto;
import com.pawradise.lostandfoundservice.dto.CandidatureDto;
import com.pawradise.lostandfoundservice.dto.ClaimVerificationResult;
import com.pawradise.lostandfoundservice.dto.MedicalRecordDto;
import com.pawradise.lostandfoundservice.entity.OwnershipClaim;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.enums.VerificationDecision;
import com.pawradise.lostandfoundservice.exception.NotFoundException;
import com.pawradise.lostandfoundservice.exception.ServiceUnavailableException;
import com.pawradise.lostandfoundservice.feignClient.AdoptionClient;
import com.pawradise.lostandfoundservice.feignClient.VetCareClient;
import com.pawradise.lostandfoundservice.repository.OwnershipClaimRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ClaimVerificationService {

    private static final Pattern SPLIT_PATTERN = Pattern.compile("[,;/]|\\band\\b|\\bet\\b");
    private static final Set<String> NONE_VALUES = Set.of("none", "aucune", "aucun", "n/a", "");

    private final OwnershipClaimRepository claims;
    private final VetCareClient vetCareClient;
    private final AdoptionClient adoptionClient;
    private final AnimalIdentityResolver animalIdentityResolver;
    private final OwnershipClaimService claimService;

    @Value("${lostfound.claims.auto-accept-score:0.8}")
    private double autoAcceptScore;

    @Value("${lostfound.claims.auto-reject-score:0.4}")
    private double autoRejectScore;

    public ClaimVerificationService(OwnershipClaimRepository claims,
                                    VetCareClient vetCareClient,
                                    AdoptionClient adoptionClient,
                                    AnimalIdentityResolver animalIdentityResolver,
                                    OwnershipClaimService claimService) {
        this.claims = claims;
        this.vetCareClient = vetCareClient;
        this.adoptionClient = adoptionClient;
        this.animalIdentityResolver = animalIdentityResolver;
        this.claimService = claimService;
    }

    @Transactional
    public ClaimVerificationResult verify(Long claimId) {
        OwnershipClaim claim = claims.findById(claimId)
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
        claim.requirePending();

        Report report = claim.getReport();
        CaseAccess.active(report);
        Long animalId = animalIdentityResolver.resolve(report);

        double score = 0.0;
        List<String> details = new ArrayList<>();
        boolean incomplete = false;
        boolean anyContradiction = false;
        int medicalMatches = 0;

        // --- VetCare check: compare declared medical info with records ---
        if (animalId != null) {
            try {
                MedicalRecordDto record = vetCareClient.getMedicalRecord(animalId);
                if (record == null) {
                    details.add("VetCare: no medical record for animal " + animalId);
                } else {
                    // Blood type
                    if (hasDeclared(claim.getDeclaredBloodType()) && hasValue(record.bloodType())) {
                        if (normalize(claim.getDeclaredBloodType()).equals(normalize(record.bloodType()))) {
                            medicalMatches++;
                            details.add("Blood type: match (+0.10)");
                        } else {
                            anyContradiction = true;
                            details.add("Blood type: mismatch (declared=" + claim.getDeclaredBloodType()
                                    + ", actual=" + record.bloodType() + ")");
                        }
                    } else {
                        details.add("Blood type: not enough data to compare");
                    }

                    // Allergies (item set comparison)
                    Set<String> declaredAllergies = toItemSet(claim.getDeclaredAllergies());
                    Set<String> actualAllergies = toItemSet(record.allergies());
                    if (declaredAllergies != null && actualAllergies != null) {
                        if (declaredAllergies.equals(actualAllergies) || !Collections.disjoint(declaredAllergies, actualAllergies)) {
                            medicalMatches++;
                            details.add("Allergies: match (+0.10)");
                        } else {
                            anyContradiction = true;
                            details.add("Allergies: mismatch");
                        }
                    } else {
                        details.add("Allergies: not enough data to compare");
                    }

                    // Conditions (item set comparison)
                    Set<String> declaredConditions = toItemSet(claim.getDeclaredConditions());
                    Set<String> actualConditions = toItemSet(record.chronicConditions());
                    if (declaredConditions != null && actualConditions != null) {
                        if (declaredConditions.equals(actualConditions) || !Collections.disjoint(declaredConditions, actualConditions)) {
                            medicalMatches++;
                            details.add("Conditions: match (+0.10)");
                        } else {
                            anyContradiction = true;
                            details.add("Conditions: mismatch");
                        }
                    } else {
                        details.add("Conditions: not enough data to compare");
                    }

                    score += Math.min(medicalMatches * 0.1, 0.3);
                    if (anyContradiction) {
                        score -= 0.2;
                        details.add("Medical contradiction penalty (-0.20)");
                    }
                }
            } catch (ServiceUnavailableException e) {
                incomplete = true;
                details.add("VetCare unavailable — verification incomplete");
            }
        } else {
            details.add("Animal not identified — medical verification skipped");
        }

        // --- Adoption check: approved adopter of this animal ---
        if (animalId != null) {
            try {
                List<AnnonceAdoptionDto> allAnnonces = adoptionClient.getAllAnnonces();
                if (allAnnonces != null) {
                    String animalIdStr = String.valueOf(animalId);
                    List<AnnonceAdoptionDto> matching = allAnnonces.stream()
                            .filter(a -> animalIdStr.equals(a.idAnimal()))
                            .sorted(Comparator.comparing(AnnonceAdoptionDto::dateAnnonce,
                                    Comparator.nullsLast(Comparator.reverseOrder())))
                            .toList();

                    String approvedAdopter = null;
                    for (AnnonceAdoptionDto annonce : matching) {
                        List<CandidatureDto> candidatures = adoptionClient.getCandidatures(annonce.id());
                        if (candidatures != null) {
                            Optional<CandidatureDto> approved = candidatures.stream()
                                    .filter(c -> "APPROUVEE".equalsIgnoreCase(c.statut()))
                                    .findFirst();
                            if (approved.isPresent()) {
                                approvedAdopter = approved.get().idCandidat();
                                break;
                            }
                        }
                    }

                    if (approvedAdopter != null) {
                        if (claim.getClaimantId().equals(approvedAdopter)) {
                            score += 0.5;
                            details.add("Adoption: claimant is the approved adopter (+0.50)");
                        } else {
                            score -= 0.3;
                            details.add("Adoption: someone else is the approved adopter (-0.30)");
                        }
                    } else {
                        details.add("Adoption: no approved adopter found");
                    }
                } else {
                    details.add("Adoption: no listings found");
                }
            } catch (ServiceUnavailableException e) {
                incomplete = true;
                details.add("Adoption service unavailable — adopter check incomplete");
            }
        }

        // --- Local evidence bonus (capped at 0.2) ---
        double evidenceScore = 0.0;
        if (claim.getEvidences() != null) {
            for (var e : claim.getEvidences()) {
                String type = e.getType() != null ? e.getType().toUpperCase(Locale.ROOT) : "";
                switch (type) {
                    case "MICROCHIP" -> evidenceScore += 0.1;
                    case "VET_RECORD" -> evidenceScore += 0.05;
                    case "INVOICE" -> evidenceScore += 0.05;
                    case "PHOTO", "VIDEO" -> evidenceScore += 0.02;
                }
            }
        }
        evidenceScore = Math.min(evidenceScore, 0.2);
        if (evidenceScore > 0) {
            score += evidenceScore;
            details.add("Evidence: +" + String.format("%.2f", evidenceScore));
        }

        score = Math.max(0.0, Math.min(score, 1.0));
        score = Math.round(score * 100.0) / 100.0;

        VerificationDecision decision;
        if (incomplete) {
            decision = VerificationDecision.INCOMPLETE;
        } else if (animalId == null) {
            decision = VerificationDecision.MANUAL_REVIEW;
            details.add("Animal not identified — manual review required");
        } else if (score >= autoAcceptScore) {
            decision = VerificationDecision.AUTO_ACCEPTED;
        } else if (score < autoRejectScore) {
            decision = VerificationDecision.AUTO_REJECTED;
        } else {
            decision = VerificationDecision.MANUAL_REVIEW;
        }

        claim.setVerificationScore(score);
        claim.setVerificationDecision(decision);
        claim.setVerifiedAt(LocalDateTime.now());
        claim.setVerificationNotes(String.join("; ", details));
        claims.save(claim);

        if (decision == VerificationDecision.AUTO_ACCEPTED) {
            claimService.accept(claimId);
        } else if (decision == VerificationDecision.AUTO_REJECTED) {
            claimService.reject(claimId);
        }

        return new ClaimVerificationResult(claimId, report.getId(), score, decision, details);
    }

    private static boolean hasDeclared(String value) {
        return value != null && !value.isBlank()
                && !NONE_VALUES.contains(value.trim().toLowerCase(Locale.ROOT));
    }

    private static boolean hasValue(String value) {
        return value != null && !value.isBlank()
                && !NONE_VALUES.contains(value.trim().toLowerCase(Locale.ROOT));
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static Set<String> toItemSet(String value) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (NONE_VALUES.contains(trimmed)) return Set.of();
        return SPLIT_PATTERN.splitAsStream(trimmed)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }
}
