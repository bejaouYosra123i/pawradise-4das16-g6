package com.pawradise.animal_rescue_service.service;

import com.pawradise.animal_rescue_service.client.VetCareClient;
import com.pawradise.animal_rescue_service.client.dto.VetMedicalRecordDTO;
import com.pawradise.animal_rescue_service.client.dto.VetVaccinationStatusDTO;
import com.pawradise.animal_rescue_service.dto.MissionCompleteRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionCompleteResponseDTO;
import com.pawradise.animal_rescue_service.dto.RescueAssignmentResponseDTO;
import com.pawradise.animal_rescue_service.dto.RescueMissionCreateDTO;
import com.pawradise.animal_rescue_service.dto.RescueMissionResponseDTO;
import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.entity.RescueRequest;
import com.pawradise.animal_rescue_service.entity.RescueTeam;
import com.pawradise.animal_rescue_service.enums.MissionOutcome;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.enums.RequestStatus;
import com.pawradise.animal_rescue_service.enums.TeamStatus;
import com.pawradise.animal_rescue_service.enums.TeamType;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import com.pawradise.animal_rescue_service.exception.BusinessConflictException;
import com.pawradise.animal_rescue_service.exception.ResourceNotFoundException;
import com.pawradise.animal_rescue_service.mapper.RescueMissionMapper;
import com.pawradise.animal_rescue_service.mapper.RescueTeamMapper;
import com.pawradise.animal_rescue_service.messaging.event.AnimalReadyForAdoptionEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueMissionCompletedEvent;
import com.pawradise.animal_rescue_service.messaging.publisher.RescueEventPublisher;
import com.pawradise.animal_rescue_service.repository.RescueMissionRepository;
import com.pawradise.animal_rescue_service.repository.RescueRequestRepository;
import com.pawradise.animal_rescue_service.repository.RescueTeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RescueMissionService {

    private final RescueMissionRepository missionRepository;
    private final RescueRequestRepository requestRepository;
    private final RescueTeamRepository teamRepository;
    private final RescueMissionMapper mapper;
    private final RescueTeamMapper teamMapper;
    private final VetCareClient vetCareClient;
    private final RescueEventPublisher eventPublisher;

    @Transactional
    public RescueMissionResponseDTO create(RescueMissionCreateDTO dto) {
        RescueRequest request = requestRepository.findById(dto.requestId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable : " + dto.requestId()));

        if (request.getStatus() != RequestStatus.PENDING || missionRepository.existsByRequestId(request.getId())) {
            throw new BusinessConflictException(
                    "Impossible de créer une mission : la demande #" + request.getId()
                            + " est déjà au statut " + request.getStatus());
        }

        String normalizedCode = dto.missionCode().trim();
        if (missionRepository.existsByMissionCodeIgnoreCase(normalizedCode)) {
            throw new BusinessConflictException(
                    "Impossible de créer la mission : le code '" + normalizedCode + "' existe déjà");
        }

        RescueMission mission = mapper.toEntity(dto, request);
        request.setStatus(RequestStatus.MISSION_CREATED);
        requestRepository.save(request);

        RescueMission saved = missionRepository.save(mission);
        return mapper.toResponse(saved);
    }

    /**
     * Affectation manuelle contrôlée d'une équipe avec vérification médicale et vaccinale sur VetCare.
     */
    @Transactional
    public RescueAssignmentResponseDTO assignTeam(Long missionId, Long teamId) {
        RescueMission mission = getEntity(missionId);
        validateMissionAssignable(mission);

        RescueTeam team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Équipe introuvable : " + teamId));

        if (!team.isAvailable()) {
            throw new BusinessConflictException(
                    "L'équipe '" + team.getName() + "' n'est pas disponible (statut : " + team.getStatus() + ")");
        }

        UrgencyLevel urgency = mission.getRequest().getUrgencyLevel();
        VetCareEvaluation evaluation = evaluateAnimalViaVetCare(mission.getRequest().getAnimalId());
        validateTeamAuthorization(team, urgency, evaluation.medicalRisk());

        applyTeamAssignment(mission, team, evaluation);

        String reason = String.format(
                "Équipe %s (%s) affectée après contrôle VetCare (risque médical=%s, urgence=%s)",
                team.getName(), team.getType(), evaluation.medicalRisk(), urgency);

        return new RescueAssignmentResponseDTO(
                mapper.toResponse(mission),
                teamMapper.toResponse(team),
                "MANUAL_CONTROLLED",
                reason,
                evaluation.vetCareChecked(),
                evaluation.medicalRisk(),
                evaluation.medicalRecord(),
                evaluation.vaccinationStatus()
        );
    }

    /**
     * Sélection automatique intelligente selon l'urgence :
     * - CRITICAL / HIGH : vétérinaire disponible le plus proche de l'adresse du sauvetage.
     * - LOW / MEDIUM : meilleur vétérinaire / équipe disponible (note + spécialisation VET).
     */
    @Transactional
    public RescueAssignmentResponseDTO smartAssignTeam(Long missionId) {
        RescueMission mission = getEntity(missionId);
        validateMissionAssignable(mission);

        RescueRequest request = mission.getRequest();
        UrgencyLevel urgency = request.getUrgencyLevel();
        VetCareEvaluation evaluation = evaluateAnimalViaVetCare(request.getAnimalId());

        List<RescueTeam> availableTeams = teamRepository.findByStatus(TeamStatus.AVAILABLE);
        if (availableTeams.isEmpty()) {
            throw new BusinessConflictException("Aucune équipe de sauvetage n'est disponible actuellement");
        }

        List<RescueTeam> eligibleTeams = filterEligibleTeams(availableTeams, urgency, evaluation.medicalRisk());
        if (eligibleTeams.isEmpty()) {
            throw new BusinessConflictException(
                    "Aucune équipe habilitée disponible (risque médical="
                            + evaluation.medicalRisk() + ", urgence=" + urgency + ")");
        }

        boolean urgentMode = urgency == UrgencyLevel.CRITICAL || urgency == UrgencyLevel.HIGH;
        String location = request.getLocationAddress();

        Comparator<RescueTeam> comparator = urgentMode
                ? Comparator
                        .comparingInt((RescueTeam t) -> computeProximityScore(location, t.getBaseZone())).reversed()
                        .thenComparingInt((RescueTeam t) -> t.getType() == TeamType.VET ? 0 : 1)
                        .thenComparing(Comparator.comparingDouble(this::safeRating).reversed())
                        .thenComparingLong(RescueTeam::getId)
                : Comparator
                        .comparingInt((RescueTeam t) -> t.getType() == TeamType.VET ? 0 : 1)
                        .thenComparing(Comparator.comparingDouble(this::safeRating).reversed())
                        .thenComparing(Comparator.comparingInt((RescueTeam t) -> computeProximityScore(location, t.getBaseZone())).reversed())
                        .thenComparingLong(RescueTeam::getId);

        RescueTeam selected = eligibleTeams.stream()
                .min(comparator)
                .orElseThrow(() -> new BusinessConflictException("Impossible de sélectionner une équipe"));

        applyTeamAssignment(mission, selected, evaluation);

        String strategy = urgentMode ? "NEAREST_VET_URGENT" : "BEST_RATED_VET";
        int proximity = computeProximityScore(location, selected.getBaseZone());
        String reason = urgentMode
                ? String.format(
                        "Urgence %s : équipe '%s' (%s) la plus proche de '%s' sélectionnée (zone=%s, score proximité=%d, note=%.1f/5)",
                        urgency, selected.getName(), selected.getType(), location, selected.getBaseZone(), proximity, safeRating(selected))
                : String.format(
                        "Urgence %s : meilleure équipe '%s' (%s) sélectionnée (note=%.1f/5, zone=%s, risque médical=%s)",
                        urgency, selected.getName(), selected.getType(), safeRating(selected), selected.getBaseZone(), evaluation.medicalRisk());

        return new RescueAssignmentResponseDTO(
                mapper.toResponse(mission),
                teamMapper.toResponse(selected),
                strategy,
                reason,
                evaluation.vetCareChecked(),
                evaluation.medicalRisk(),
                evaluation.medicalRecord(),
                evaluation.vaccinationStatus()
        );
    }

    /**
     * Démarre l'intervention sur le terrain (ASSIGNED -> ON_SITE).
     */
    @Transactional
    public RescueMissionResponseDTO startMission(Long missionId) {
        RescueMission mission = getEntity(missionId);
        if (mission.getStatus() != MissionStatus.ASSIGNED) {
            throw new BusinessConflictException(
                    "La mission #" + missionId + " ne peut démarrer que depuis le statut ASSIGNED (actuel : "
                            + mission.getStatus() + ")");
        }
        mission.setStatus(MissionStatus.ON_SITE);
        mission.setStartedAt(LocalDateTime.now());
        return mapper.toResponse(missionRepository.save(mission));
    }

    /**
     * Clôture décisionnelle d'une mission (ASSIGNED/ON_SITE -> COMPLETED),
     * libère l'équipe, ferme la demande et publie les événements asynchrones RabbitMQ.
     */
    @Transactional
    public MissionCompleteResponseDTO completeMission(Long missionId, MissionCompleteRequestDTO dto) {
        RescueMission mission = getEntity(missionId);
        if (mission.getStatus() == MissionStatus.COMPLETED) {
            throw new BusinessConflictException("La mission #" + missionId + " est déjà terminée");
        }
        if (mission.getStatus() == MissionStatus.PROPOSED || mission.getTeam() == null) {
            throw new BusinessConflictException(
                    "Impossible de clôturer la mission #" + missionId + " sans équipe affectée");
        }

        boolean readyForAdoption = Boolean.TRUE.equals(dto.readyForAdoption());
        if (readyForAdoption && (dto.outcome() == MissionOutcome.ANIMAL_NOT_FOUND
                || dto.outcome() == MissionOutcome.REFERRED_TO_VET)) {
            throw new BusinessConflictException(
                    "Incohérence métier : une mission avec l'issue " + dto.outcome()
                            + " ne peut pas marquer l'animal prêt pour l'adoption");
        }

        LocalDateTime now = LocalDateTime.now();
        mission.setStatus(MissionStatus.COMPLETED);
        mission.setCompletedAt(now);
        mission.setOutcome(dto.outcome());
        mission.setReadyForAdoption(readyForAdoption);
        if (dto.animalCondition() != null && !dto.animalCondition().isBlank()) {
            mission.setAnimalCondition(dto.animalCondition().trim());
        }

        RescueTeam team = mission.getTeam();
        team.setStatus(TeamStatus.AVAILABLE);
        teamRepository.save(team);

        RescueRequest request = mission.getRequest();
        request.setStatus(RequestStatus.CLOSED);
        requestRepository.save(request);

        RescueMission saved = missionRepository.save(mission);

        boolean completedEventPublished = false;
        boolean adoptionEventPublished = false;

        try {
            eventPublisher.publishMissionCompleted(new RescueMissionCompletedEvent(
                    saved.getId(),
                    saved.getMissionCode(),
                    request.getId(),
                    request.getAnimalId(),
                    request.getAnimalType(),
                    team.getId(),
                    saved.getOutcome(),
                    saved.getAnimalCondition(),
                    saved.getReadyForAdoption(),
                    request.getUrgencyLevel(),
                    saved.getCompletedAt()
            ));
            completedEventPublished = true;
        } catch (Exception ex) {
            log.error("Échec de publication RescueMissionCompleted pour mission {} : {}",
                    saved.getId(), ex.getMessage());
        }

        if (readyForAdoption) {
            try {
                eventPublisher.publishAnimalReadyForAdoption(new AnimalReadyForAdoptionEvent(
                        saved.getId(),
                        saved.getMissionCode(),
                        request.getAnimalId(),
                        request.getAnimalType(),
                        team.getBaseZone(),
                        saved.getAnimalCondition(),
                        saved.getCompletedAt()
                ));
                adoptionEventPublished = true;
            } catch (Exception ex) {
                log.error("Échec de publication AnimalReadyForAdoption pour mission {} : {}",
                        saved.getId(), ex.getMessage());
            }
        }

        String summary = String.format(
                "Mission %s clôturée (%s), équipe '%s' libérée, événement VetCare=%s, événement Adoption=%s",
                saved.getMissionCode(), saved.getOutcome(), team.getName(),
                completedEventPublished ? "PUBLIÉ" : "NON PUBLIÉ",
                readyForAdoption ? (adoptionEventPublished ? "PUBLIÉ" : "NON PUBLIÉ") : "NON REQUIS");

        return new MissionCompleteResponseDTO(
                mapper.toResponse(saved),
                completedEventPublished,
                adoptionEventPublished,
                summary
        );
    }

    @Transactional(readOnly = true)
    public List<RescueMissionResponseDTO> findAll(MissionStatus status) {
        List<RescueMission> missions =
                status == null ? missionRepository.findAll()
                        : missionRepository.findByStatus(status);
        return missions.stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RescueMissionResponseDTO findById(Long id) {
        return mapper.toResponse(getEntity(id));
    }

    @Transactional
    public RescueMissionResponseDTO update(Long id, RescueMissionCreateDTO dto) {
        RescueMission existing = getEntity(id);
        if (dto.requestId() != null && existing.getRequest() != null
                && !dto.requestId().equals(existing.getRequest().getId())) {
            throw new BusinessConflictException(
                    "Impossible de rattacher la mission #" + id + " à une autre demande");
        }
        String normalizedCode = dto.missionCode().trim();
        if (missionRepository.existsByMissionCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new BusinessConflictException(
                    "Le code mission '" + normalizedCode + "' est déjà utilisé par une autre mission");
        }
        mapper.updateEntity(existing, dto);
        return mapper.toResponse(missionRepository.save(existing));
    }

    @Transactional
    public void delete(Long id) {
        RescueMission mission = getEntity(id);
        if (mission.getStatus() == MissionStatus.ASSIGNED || mission.getStatus() == MissionStatus.ON_SITE) {
            throw new BusinessConflictException(
                    "Impossible de supprimer la mission #" + id
                            + " : elle est liée à une opération en cours (statut " + mission.getStatus() + ")");
        }
        if (mission.getStatus() == MissionStatus.PROPOSED && mission.getRequest() != null
                && mission.getRequest().getStatus() == RequestStatus.MISSION_CREATED) {
            RescueRequest request = mission.getRequest();
            request.setStatus(RequestStatus.PENDING);
            requestRepository.save(request);
        }
        missionRepository.delete(mission);
    }

    private void validateMissionAssignable(RescueMission mission) {
        if (mission.getStatus() != MissionStatus.PROPOSED) {
            throw new BusinessConflictException(
                    "La mission #" + mission.getId() + " n'est plus affectable (statut : " + mission.getStatus() + ")");
        }
    }

    private VetCareEvaluation evaluateAnimalViaVetCare(Long animalId) {
        if (animalId == null) {
            return new VetCareEvaluation(false, false, null, null,
                    "[VetCare] Animal non identifié (aucun dossier préalable)");
        }

        String notFoundMsg = "Dossier médical ou vaccinal introuvable dans VetCare pour l'animal #" + animalId;
        VetMedicalRecordDTO medicalRecord = RemoteServiceHelper.execute(
                "VetCare", notFoundMsg, () -> vetCareClient.getMedicalRecord(animalId));
        VetVaccinationStatusDTO vaccinationStatus = RemoteServiceHelper.execute(
                "VetCare", notFoundMsg, () -> vetCareClient.getVaccinationStatus(animalId));

        boolean hasAllergies = isPresentCondition(medicalRecord.allergies());
        boolean hasChronic = isPresentCondition(medicalRecord.chronicConditions());
        boolean vaccinesOverdue = vaccinationStatus == null
                || !vaccinationStatus.upToDate()
                || (vaccinationStatus.overdueVaccines() != null && !vaccinationStatus.overdueVaccines().isEmpty());

        boolean medicalRisk = hasAllergies || hasChronic || vaccinesOverdue;

        StringBuilder alert = new StringBuilder("[VetCare]");
        if (medicalRecord.bloodType() != null && !medicalRecord.bloodType().isBlank()) {
            alert.append(" Sang=").append(medicalRecord.bloodType());
        }
        if (hasAllergies) {
            alert.append(" | Allergies=").append(medicalRecord.allergies());
        }
        if (hasChronic) {
            alert.append(" | Pathologies=").append(medicalRecord.chronicConditions());
        }
        if (vaccinesOverdue) {
            List<String> overdue = vaccinationStatus != null ? vaccinationStatus.overdueVaccines() : List.of();
            alert.append(" | Vaccins non à jour=").append(overdue);
        }
        if (!medicalRisk) {
            alert.append(" Bilan médical et vaccinal conforme");
        }

        return new VetCareEvaluation(true, medicalRisk, medicalRecord, vaccinationStatus, alert.toString());
    }

    private void validateTeamAuthorization(RescueTeam team, UrgencyLevel urgency, boolean medicalRisk) {
        if (medicalRisk && urgency == UrgencyLevel.CRITICAL && team.getType() != TeamType.VET) {
            throw new BusinessConflictException(
                    "Animal à risque médical en urgence CRITIQUE : seule une équipe VET peut intervenir");
        }
        if ((medicalRisk || urgency == UrgencyLevel.CRITICAL || urgency == UrgencyLevel.HIGH)
                && team.getType() == TeamType.VOLUNTEER) {
            throw new BusinessConflictException(
                    "Équipe VOLUNTEER non habilitée : contrôle médical VetCare à risque ou urgence " + urgency);
        }
    }

    private List<RescueTeam> filterEligibleTeams(List<RescueTeam> available, UrgencyLevel urgency, boolean medicalRisk) {
        if (medicalRisk || urgency == UrgencyLevel.CRITICAL) {
            return available.stream()
                    .filter(t -> t.getType() == TeamType.VET)
                    .toList();
        }
        if (urgency == UrgencyLevel.HIGH) {
            return available.stream()
                    .filter(t -> t.getType() == TeamType.VET || t.getType() == TeamType.ASSOCIATION)
                    .toList();
        }
        return available;
    }

    private void applyTeamAssignment(RescueMission mission, RescueTeam team, VetCareEvaluation evaluation) {
        mission.setTeam(team);
        mission.setStatus(MissionStatus.ASSIGNED);

        String currentCondition = mission.getAnimalCondition();
        if (currentCondition == null || currentCondition.isBlank()) {
            mission.setAnimalCondition(evaluation.alertNote());
        } else if (!currentCondition.contains("[VetCare]")) {
            mission.setAnimalCondition(currentCondition + " | " + evaluation.alertNote());
        }

        team.setStatus(TeamStatus.ON_MISSION);
        teamRepository.save(team);
        missionRepository.save(mission);
    }

    private int computeProximityScore(String locationAddress, String baseZone) {
        if (locationAddress == null || baseZone == null || locationAddress.isBlank() || baseZone.isBlank()) {
            return 1;
        }
        String normAddr = locationAddress.toLowerCase(Locale.ROOT).trim();
        String normZone = baseZone.toLowerCase(Locale.ROOT).trim();
        if (normAddr.contains(normZone) || normZone.contains(normAddr)) {
            return 3;
        }
        Set<String> zoneTokens = Arrays.stream(normZone.split("[,;\\s\\-]+"))
                .filter(tok -> tok.length() >= 3)
                .collect(Collectors.toSet());
        for (String token : zoneTokens) {
            if (normAddr.contains(token)) {
                return 2;
            }
        }
        return 1;
    }

    private double safeRating(RescueTeam team) {
        return team.getRating() != null ? team.getRating() : 4.0;
    }

    private boolean isPresentCondition(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return !normalized.equals("NONE") && !normalized.equals("AUCUNE") && !normalized.equals("RAS");
    }

    private RescueMission getEntity(Long id) {
        return missionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Mission introuvable : " + id));
    }

    private record VetCareEvaluation(
            boolean vetCareChecked,
            boolean medicalRisk,
            VetMedicalRecordDTO medicalRecord,
            VetVaccinationStatusDTO vaccinationStatus,
            String alertNote
    ) {
    }
}
