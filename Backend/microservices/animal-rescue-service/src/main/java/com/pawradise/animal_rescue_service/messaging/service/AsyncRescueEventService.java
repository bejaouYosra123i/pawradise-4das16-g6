package com.pawradise.animal_rescue_service.messaging.service;

import com.pawradise.animal_rescue_service.entity.ProcessedAsyncEvent;
import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.entity.RescueRequest;
import com.pawradise.animal_rescue_service.entity.ResourceRequirement;
import com.pawradise.animal_rescue_service.enums.MissionOutcome;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.enums.RequestStatus;
import com.pawradise.animal_rescue_service.enums.ResourceStatus;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import com.pawradise.animal_rescue_service.messaging.event.AdoptionCompletedEvent;
import com.pawradise.animal_rescue_service.messaging.event.HotzoneAlertEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueReferralRequestedEvent;
import com.pawradise.animal_rescue_service.repository.ProcessedAsyncEventRepository;
import com.pawradise.animal_rescue_service.repository.RescueMissionRepository;
import com.pawradise.animal_rescue_service.repository.RescueRequestRepository;
import com.pawradise.animal_rescue_service.repository.ResourceRequirementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncRescueEventService {

    private static final List<RequestStatus> ACTIVE_REQUEST_STATUSES =
            List.of(RequestStatus.PENDING, RequestStatus.MISSION_CREATED);

    private static final List<String> CRITICAL_KEYWORDS = List.of(
            "hemorragie", "hémorragie", "accident", "voiture", "inconscient",
            "critique", "saignement", "fracture", "urgence", "chiot", "chaton"
    );

    private final RescueRequestRepository requestRepository;
    private final RescueMissionRepository missionRepository;
    private final ResourceRequirementRepository resourceRepository;
    private final ProcessedAsyncEventRepository processedEventRepository;

    /**
     * Asynchrone 2 (Consommateur AdoptionCompleted) :
     * Clôture automatiquement les demandes PENDING ou missions PROPOSED encore ouvertes
     * pour l'animal adopté, et annote les missions déjà en cours sur le terrain.
     */
    @Transactional
    public void handleAdoptionCompleted(AdoptionCompletedEvent event) {
        if (event == null) {
            return;
        }

        String eventKey = "ADOPTION_COMPLETED:" + (event.candidatureId() != null
                ? event.candidatureId()
                : event.annonceId() + ":" + event.idAnimal());

        if (processedEventRepository.existsByEventKey(eventKey)) {
            log.info("Événement {} déjà traité (idempotence)", eventKey);
            return;
        }

        Long animalId = parseAnimalId(event.idAnimal());
        if (animalId == null) {
            log.warn("AdoptionCompleted ignoré : idAnimal='{}' non numérique", event.idAnimal());
            processedEventRepository.save(new ProcessedAsyncEvent(eventKey, "ADOPTION_COMPLETED_IGNORED"));
            return;
        }

        List<RescueRequest> activeRequests =
                requestRepository.findByAnimalIdAndStatusIn(animalId, ACTIVE_REQUEST_STATUSES);

        for (RescueRequest req : activeRequests) {
            String note = "[Adoption #" + event.candidatureId() + "] Animal adopté le " + event.dateAdoption();
            if (req.getStatus() == RequestStatus.PENDING) {
                req.setStatus(RequestStatus.CLOSED);
                req.setTriageNotes(appendNote(req.getTriageNotes(), note + " -> demande clôturée automatiquement"));
                requestRepository.save(req);
            } else if (req.getStatus() == RequestStatus.MISSION_CREATED) {
                missionRepository.findByRequestId(req.getId()).ifPresent(mission -> {
                    if (mission.getStatus() == MissionStatus.PROPOSED) {
                        mission.setStatus(MissionStatus.COMPLETED);
                        mission.setCompletedAt(LocalDateTime.now());
                        mission.setOutcome(MissionOutcome.ANIMAL_SECURED);
                        mission.setReadyForAdoption(false);
                        mission.setAnimalCondition(appendNote(mission.getAnimalCondition(),
                                note + " -> mission clôturée avant départ"));
                        missionRepository.save(mission);

                        List<ResourceRequirement> requirements = resourceRepository.findByMissionId(mission.getId());
                        for (ResourceRequirement r : requirements) {
                            if (r.getStatus() == ResourceStatus.REQUESTED) {
                                r.setStatus(ResourceStatus.REJECTED);
                                resourceRepository.save(r);
                            }
                        }
                        req.setStatus(RequestStatus.CLOSED);
                        req.setTriageNotes(appendNote(req.getTriageNotes(), note + " -> dossier clôturé"));
                        requestRepository.save(req);
                    } else if (mission.getStatus() == MissionStatus.ASSIGNED
                            || mission.getStatus() == MissionStatus.ON_SITE) {
                        mission.setAnimalCondition(appendNote(mission.getAnimalCondition(),
                                note + " -> alerte équipe terrain"));
                        missionRepository.save(mission);
                    }
                });
            }
        }

        processedEventRepository.save(new ProcessedAsyncEvent(eventKey, "ADOPTION_COMPLETED"));
        log.info("AdoptionCompleted traité pour animal {} ({} demandes actives vérifiées)",
                animalId, activeRequests.size());
    }

    /**
     * Asynchrone 3 (Consommateur RescueReferralRequested) :
     * Traite les signalements d'animaux blessés émis par Lost & Found,
     * détecte les doublons, qualifie l'urgence et pré-crée une mission PROPOSED si CRITICAL.
     */
    // A cluster requests triage. It is not evidence of injury or a completed mission.
    @Transactional
    public void handleHotzone(HotzoneAlertEvent alert) {
        if (alert == null || alert.lostReportId() == null || alert.lastSeenAt() == null
                || alert.centroidLatitude() == null || alert.centroidLongitude() == null
                || !hasText(alert.animalType())) return;
        String key = "HOTZONE:" + alert.lostReportId() + ":" + alert.lastSeenAt();
        if (processedEventRepository.existsByEventKey(key)) return;
        if (!requestRepository.existsBySourceReportIdAndStatusIn(alert.lostReportId(), ACTIVE_REQUEST_STATUSES)) {
            RescueRequest request = new RescueRequest();
            request.setSourceReportId(alert.lostReportId());
            request.setAnimalType(alert.animalType());
            request.setReporterName("Lost & Found");
            request.setPhotoUrl(alert.photoUrl());
            request.setLocationAddress(alert.centroidLatitude() + ", " + alert.centroidLongitude());
            request.setDescription("Lost animal #" + alert.lostReportId() + ": " + alert.sightingsCount()
                    + " sightings within " + alert.radiusKm() + " km, last seen " + alert.lastSeenAt());
            request.setUrgencyLevel(alert.medicalPriority() ? UrgencyLevel.HIGH : UrgencyLevel.MEDIUM);
            request.setStatus(RequestStatus.PENDING);
            requestRepository.save(request);
        }
        processedEventRepository.save(new ProcessedAsyncEvent(key, "LOST_PET_HOTZONE"));
    }

    @Transactional
    public void handleRescueReferralRequested(RescueReferralRequestedEvent event) {
        if (event == null || !hasText(event.animalType())) {
            log.warn("RescueReferralRequested ignoré : type d'animal absent");
            return;
        }

        String eventKey = event.reportId() != null ? "RESCUE_REFERRAL:" + event.reportId() : null;
        if (eventKey != null && processedEventRepository.existsByEventKey(eventKey)) {
            log.info("Événement {} déjà traité (idempotence)", eventKey);
            return;
        }
        if (event.reportId() != null
                && requestRepository.existsBySourceReportIdAndStatusIn(event.reportId(), ACTIVE_REQUEST_STATUSES)) {
            log.info("Signalement #{} déjà associé à une demande active", event.reportId());
            if (eventKey != null) {
                processedEventRepository.save(new ProcessedAsyncEvent(eventKey, "RESCUE_REFERRAL_DUPLICATE"));
            }
            return;
        }

        String effectiveAddress = hasText(event.locationAddress())
                ? event.locationAddress().trim()
                : (hasText(event.city()) ? event.city().trim() : "Zone signalement #" + event.reportId());

        RescueRequest duplicateOf = findActiveDuplicate(event.animalType(), effectiveAddress, event.city());

        UrgencyLevel computedUrgency = computeUrgency(event);
        String enrichedDescription = buildDescription(event);

        RescueRequest request = new RescueRequest();
        request.setSourceReportId(event.reportId());
        request.setAnimalId(event.animalId());
        request.setAnimalType(event.animalType().trim());
        request.setReporterName(hasText(event.reporterName()) ? event.reporterName().trim() : "Signalement Lost & Found");
        request.setReporterPhone(event.reporterPhone());
        request.setDescription(enrichedDescription);
        request.setPhotoUrl(event.photoUrl());
        request.setLocationAddress(effectiveAddress);
        request.setUrgencyLevel(computedUrgency);
        request.triage();

        if (duplicateOf != null) {
            request.setStatus(RequestStatus.DISCARDED);
            request.setTriageNotes("Doublon automatique détecté avec la demande active #" + duplicateOf.getId());
            requestRepository.save(request);
            if (eventKey != null) {
                processedEventRepository.save(new ProcessedAsyncEvent(eventKey, "RESCUE_REFERRAL_DISCARDED"));
            }
            log.info("RescueReferralRequested #{} classé en DISCARDED (doublon de #{})",
                    event.reportId(), duplicateOf.getId());
            return;
        }

        if (computedUrgency == UrgencyLevel.CRITICAL) {
            request.setStatus(RequestStatus.MISSION_CREATED);
            request.setTriageNotes("Urgence CRITIQUE détectée -> mission PROPOSED pré-créée automatiquement");
            RescueRequest savedRequest = requestRepository.save(request);

            RescueMission autoMission = new RescueMission();
            autoMission.setMissionCode("AUTO-LF-" + (event.reportId() != null ? event.reportId() : savedRequest.getId()));
            autoMission.setStatus(MissionStatus.PROPOSED);
            autoMission.setAnimalCondition("Signalement blessé Lost & Found : " + enrichedDescription);
            autoMission.setRequest(savedRequest);
            missionRepository.save(autoMission);
        } else {
            request.setStatus(RequestStatus.PENDING);
            request.setTriageNotes("Créée automatiquement depuis Lost & Found (urgence=" + computedUrgency + ")");
            requestRepository.save(request);
        }

        if (eventKey != null) {
            processedEventRepository.save(new ProcessedAsyncEvent(eventKey, "RESCUE_REFERRAL_PROCESSED"));
        }
        log.info("RescueReferralRequested #{} traité avec urgence {}", event.reportId(), computedUrgency);
    }

    private RescueRequest findActiveDuplicate(String animalType, String address, String city) {
        String normAddr = normalize(address);
        String normCity = normalize(city);
        List<RescueRequest> activeSameType =
                requestRepository.findByAnimalTypeIgnoreCaseAndStatusIn(animalType.trim(), ACTIVE_REQUEST_STATUSES);

        for (RescueRequest active : activeSameType) {
            String activeAddr = normalize(active.getLocationAddress());
            if (!normAddr.isEmpty() && (activeAddr.equals(normAddr)
                    || activeAddr.contains(normAddr)
                    || normAddr.contains(activeAddr))) {
                return active;
            }
            if (!normCity.isEmpty() && activeAddr.contains(normCity)) {
                return active;
            }
        }
        return null;
    }

    private UrgencyLevel computeUrgency(RescueReferralRequestedEvent event) {
        String desc = event.description() != null ? event.description().toLowerCase(Locale.ROOT) : "";
        boolean criticalKeyword = CRITICAL_KEYWORDS.stream().anyMatch(desc::contains);
        if (Boolean.TRUE.equals(event.injured()) && criticalKeyword) {
            return UrgencyLevel.CRITICAL;
        }
        if (Boolean.TRUE.equals(event.injured()) || criticalKeyword) {
            return UrgencyLevel.HIGH;
        }
        return UrgencyLevel.MEDIUM;
    }

    private String buildDescription(RescueReferralRequestedEvent event) {
        StringBuilder sb = new StringBuilder();
        if (hasText(event.description())) {
            sb.append(event.description().trim());
        } else {
            sb.append("Animal trouvé signalé pour sauvetage");
        }
        if (hasText(event.breed())) {
            sb.append(" | Race: ").append(event.breed().trim());
        }
        if (hasText(event.color())) {
            sb.append(" | Couleur: ").append(event.color().trim());
        }
        String text = sb.toString();
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }

    private Long parseAnimalId(String idAnimal) {
        if (!hasText(idAnimal)) {
            return null;
        }
        try {
            return Long.parseLong(idAnimal.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String appendNote(String existing, String addition) {
        if (!hasText(existing)) {
            return addition;
        }
        String combined = existing + " | " + addition;
        return combined.length() > 1000 ? combined.substring(0, 1000) : combined;
    }

    private String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
