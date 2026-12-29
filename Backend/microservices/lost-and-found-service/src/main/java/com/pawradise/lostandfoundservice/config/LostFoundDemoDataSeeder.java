package com.pawradise.lostandfoundservice.config;

import com.pawradise.lostandfoundservice.entity.Evidence;
import com.pawradise.lostandfoundservice.entity.FoundReport;
import com.pawradise.lostandfoundservice.entity.LostReport;
import com.pawradise.lostandfoundservice.entity.OwnershipClaim;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.entity.Sighting;
import com.pawradise.lostandfoundservice.event.HotzoneAlertEvent;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.ClaimStatus;
import com.pawradise.lostandfoundservice.enums.ClosureReason;
import com.pawradise.lostandfoundservice.enums.MedicalCheck;
import com.pawradise.lostandfoundservice.repository.OwnershipClaimRepository;
import com.pawradise.lostandfoundservice.repository.ReportRepository;
import com.pawradise.lostandfoundservice.repository.SightingRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Opt-in fixtures for a local Lost & Found environment. Never active in the normal application profile. */
@Component
@Profile("lostfound-demo")
public class LostFoundDemoDataSeeder implements ApplicationRunner {
    private static final String SEED_OWNER = "pawradise-development-fixture";
    private final ReportRepository reports;
    private final SightingRepository sightings;
    private final OwnershipClaimRepository claims;
    private final ApplicationEventPublisher eventPublisher;

    public LostFoundDemoDataSeeder(ReportRepository reports, SightingRepository sightings,
                                   OwnershipClaimRepository claims, ApplicationEventPublisher eventPublisher) {
        this.reports = reports;
        this.sightings = sightings;
        this.claims = claims;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (reports.existsByReporterId(SEED_OWNER)) return;

        LostReport urgentLost = lost("Milo", "Golden retriever", "Golden", "Blue collar",
                "Friendly dog, last seen near the park. Needs daily heart medication.", "Tunis",
                36.8067, 10.1815, true, "Daily heart medication", LocalDate.now().minusDays(1));
        urgentLost.setAnimalId(900001L);
        urgentLost.setMedicalCheck(MedicalCheck.PRIORITY);
        urgentLost.setCriticalWindowHours(24);
        urgentLost.setMedicalDeadline(LocalDateTime.now().plusHours(9));
        reports.save(urgentLost);

        LostReport hotzoneLost = lost("Luna", "European shorthair", "Grey", "White paws",
                "Grey cat with a small white patch on her chest. Please report sightings.", "Ariana",
                36.8625, 10.1956, false, null, LocalDate.now().minusDays(2));
        reports.save(hotzoneLost);
        addSighting(hotzoneLost, 36.8628, 10.1958, "Seen beside the bakery");
        addSighting(hotzoneLost, 36.8631, 10.1960, "Moving toward the small park");
        addSighting(hotzoneLost, 36.8622, 10.1952, "Seen again near the park entrance");
        LocalDateTime alertTime = LocalDateTime.now();
        hotzoneLost.setLastHotzoneAlertAt(alertTime);
        reports.save(hotzoneLost);
        eventPublisher.publishEvent(new HotzoneAlertEvent(hotzoneLost.getId(), hotzoneLost.getPetName(),
                hotzoneLost.getAnimalType(), hotzoneLost.getBreed(), hotzoneLost.getColor(), hotzoneLost.getSize(),
                hotzoneLost.getDistinctiveMarks(), hotzoneLost.getPhotoUrl(), 36.8627, 10.1957, 0.1, 3,
                alertTime.minusMinutes(20), alertTime, false, null, SEED_OWNER));

        FoundReport injured = found("Brown dog", "Mixed breed", "Brown", "Red harness",
                "Found resting beside the road; a small cut on the front paw.", "Tunis", 36.8130, 10.1760,
                true, LocalDate.now().minusDays(1));
        reports.save(injured);

        FoundReport adoptionCandidate = found("White cat", "Domestic shorthair", "White", "Green eyes",
                "Calm, healthy cat found near the community garden. No owner has come forward.", "La Marsa",
                36.8780, 10.3250, false, LocalDate.now().minusDays(20));
        reports.save(adoptionCandidate);

        FoundReport claimReview = found("Small tan dog", "Terrier mix", "Tan", "Black muzzle",
                "Found wearing a worn blue collar. Owner should describe the tag.", "Carthage",
                36.8530, 10.3230, false, LocalDate.now().minusDays(3));
        reports.save(claimReview);
        OwnershipClaim pending = claim(claimReview, "pawradise-demo-claimant",
                "He responds to the name Bobo and has a small scar on his left ear.", ClaimStatus.PENDING);
        claims.save(pending);

        FoundReport handoverReview = found("Black and white dog", "Border collie mix", "Black and white",
                "Blue fabric collar", "Owner has been verified. Staff can review the safe handover checks.",
                "Sidi Bou Said", 36.8700, 10.3470, false, LocalDate.now().minusDays(4));
        handoverReview.setStatus(CaseStatus.CLAIMED);
        reports.save(handoverReview);
        OwnershipClaim accepted = claim(handoverReview, "pawradise-demo-owner",
                "Verified owner claim for the development fixture.", ClaimStatus.ACCEPTED);
        claims.save(accepted);

        FoundReport adoptedHistory = found("Calico cat", "Domestic shorthair", "Calico", "Orange patch above eye",
                "Adopted after the holding period and a completed adoption placement.", "La Goulette",
                36.8180, 10.3050, false, LocalDate.now().minusDays(25));
        adoptedHistory.setStatus(CaseStatus.CLOSED);
        adoptedHistory.setAdoptionListingId(900001L);
        adoptedHistory.setClosureReason(ClosureReason.ADOPTED);
        adoptedHistory.setClosureNote("Adoption completed");
        adoptedHistory.setClosedAt(LocalDateTime.now().minusDays(2));
        reports.save(adoptedHistory);
    }

    private LostReport lost(String name, String breed, String color, String marks, String description,
                            String city, double lat, double lng, boolean priority, String alert, LocalDate date) {
        LostReport report = new LostReport();
        base(report, "DOG", breed, color, "Medium", marks, description, city, lat, lng);
        report.setPetName(name);
        report.setLostDate(date);
        report.setMedicalPriority(priority);
        report.setMedicalAlert(alert);
        return report;
    }

    private FoundReport found(String name, String breed, String color, String marks, String description,
                              String city, double lat, double lng, boolean injured, LocalDate date) {
        FoundReport report = new FoundReport();
        base(report, name.toLowerCase().contains("cat") ? "CAT" : "DOG", breed, color, "Medium", marks,
                description, city, lat, lng);
        report.setFoundDate(date);
        report.setInjured(injured);
        report.setRescueReferralSent(false);
        return report;
    }

    private void base(Report report, String animal, String breed, String color, String size, String marks,
                      String description, String city, double lat, double lng) {
        report.setReporterId(SEED_OWNER);
        report.setAnimalType(animal);
        report.setBreed(breed);
        report.setColor(color);
        report.setSize(size);
        report.setDistinctiveMarks(marks);
        report.setDescription(description);
        report.setCity(city);
        report.setLatitude(lat);
        report.setLongitude(lng);
        report.setStatus(CaseStatus.OPEN);
        report.setOpenedAt(LocalDateTime.now().minusDays(1));
    }

    private void addSighting(Report report, double lat, double lng, String comment) {
        Sighting sighting = new Sighting();
        sighting.setReport(report);
        sighting.setObserverId("pawradise-demo-witness");
        sighting.setSeenAt(LocalDateTime.now().minusMinutes(10));
        sighting.setLatitude(lat);
        sighting.setLongitude(lng);
        sighting.setComment(comment);
        sightings.save(sighting);
    }

    private OwnershipClaim claim(Report report, String claimant, String message, ClaimStatus status) {
        OwnershipClaim claim = new OwnershipClaim();
        claim.setReport(report);
        claim.setClaimantId(claimant);
        claim.setMessage(message);
        claim.setStatus(status);
        claim.setCreatedAt(LocalDateTime.now().minusHours(6));
        claim.setDeclaredConditions("No known conditions");
        Evidence evidence = new Evidence();
        evidence.setType("MICROCHIP");
        evidence.setFileUrl("development-fixture:microchip-record");
        claim.addEvidence(evidence);
        return claim;
    }
}
