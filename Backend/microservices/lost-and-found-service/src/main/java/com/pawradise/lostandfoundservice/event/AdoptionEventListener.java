package com.pawradise.lostandfoundservice.event;

import com.pawradise.lostandfoundservice.entity.AnimalMatch;
import com.pawradise.lostandfoundservice.entity.OwnershipClaim;
import com.pawradise.lostandfoundservice.entity.Report;
import com.pawradise.lostandfoundservice.enums.CaseStatus;
import com.pawradise.lostandfoundservice.enums.ClaimStatus;
import com.pawradise.lostandfoundservice.enums.ClosureReason;
import com.pawradise.lostandfoundservice.enums.MatchStatus;
import com.pawradise.lostandfoundservice.repository.AnimalMatchRepository;
import com.pawradise.lostandfoundservice.repository.OwnershipClaimRepository;
import com.pawradise.lostandfoundservice.repository.ReportRepository;
import com.pawradise.lostandfoundservice.security.KeycloakTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Headers;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AdoptionEventListener {

    private static final Logger log = LoggerFactory.getLogger(AdoptionEventListener.class);

    private final ReportRepository reports;
    private final OwnershipClaimRepository claimRepository;
    private final AnimalMatchRepository matchRepository;

    public AdoptionEventListener(ReportRepository reports,
                                 OwnershipClaimRepository claimRepository,
                                 AnimalMatchRepository matchRepository) {
        this.reports = reports;
        this.claimRepository = claimRepository;
        this.matchRepository = matchRepository;
    }

    @RabbitListener(queues = "lostfound.adoption-completed")
    @Transactional
    public void onAdoptionCompleted(AdoptionCompletedEvent event, @Headers Map<String, Object> headers) {
        log.info("Received adoption.completed: annonceId={}, idAnimal={}, idCandidat={}",
                event.annonceId(), event.idAnimal(), event.idCandidat());
        // Log received identity/token headers at DEBUG (Bearer value redacted).
        // There is no user SecurityContext on a RabbitMQ listener thread: any outbound
        // Feign call from this consumer automatically uses the client-credentials token
        // of the "lost-and-found-service" service account (see FeignTokenPropagationConfig).
        if (log.isDebugEnabled()) {
            log.debug("Received adoption.completed headers: {}", redactHeaders(headers));
        }

        Report report = reports.findByAdoptionListingId(event.annonceId()).orElse(null);
        if (report == null) {
            log.info("No report linked to adoption listing {}, ignoring", event.annonceId());
            return;
        }

        if (report.getStatus() == CaseStatus.CLAIMED) {
            log.warn("Report {} is CLAIMED — owner accepted, not overriding with adoption", report.getId());
            return;
        }
        if (report.isFinished()) {
            log.info("Report {} already {} — skipping adoption closure", report.getId(), report.getStatus());
            return;
        }

        report.close();
        report.setStatus(CaseStatus.CLOSED);
        report.setClosureReason(ClosureReason.ADOPTED);
        report.setClosureNote("Adopted by " + event.idCandidat() + " on " + event.dateAdoption()
                + " (candidature " + event.candidatureId() + ")");
        reports.save(report);

        for (OwnershipClaim c : claimRepository.findByReport_IdAndStatus(report.getId(), ClaimStatus.PENDING)) {
            c.reject();
            claimRepository.save(c);
        }
        for (AnimalMatch m : matchRepository.findByLostReport_IdOrFoundReport_Id(report.getId(), report.getId())) {
            if (m.getStatus() == MatchStatus.SUGGESTED) {
                m.reject();
                matchRepository.save(m);
            }
        }

        log.info("Report {} closed: adopted via listing {}", report.getId(), event.annonceId());
    }

    private static Map<String, Object> redactHeaders(Map<String, Object> headers) {
        Map<String, Object> safe = new LinkedHashMap<>();
        if (headers == null) {
            return safe;
        }
        headers.forEach((key, value) -> {
            if (KeycloakTokenProvider.AUTHORIZATION_HEADER.equalsIgnoreCase(key) && value != null
                    && value.toString().startsWith("Bearer ")) {
                safe.put(key, "Bearer ***");
            } else {
                safe.put(key, value);
            }
        });
        return safe;
    }
}
