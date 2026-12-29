package com.pawradise.animal_rescue_service.messaging;

import com.pawradise.animal_rescue_service.client.VetCareClient;
import com.pawradise.animal_rescue_service.dto.MissionCompleteRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionCompleteResponseDTO;
import com.pawradise.animal_rescue_service.entity.ProcessedAsyncEvent;
import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.entity.RescueRequest;
import com.pawradise.animal_rescue_service.entity.RescueTeam;
import com.pawradise.animal_rescue_service.entity.ResourceRequirement;
import com.pawradise.animal_rescue_service.enums.MissionOutcome;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.enums.RequestStatus;
import com.pawradise.animal_rescue_service.enums.ResourceStatus;
import com.pawradise.animal_rescue_service.enums.TeamStatus;
import com.pawradise.animal_rescue_service.enums.TeamType;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import com.pawradise.animal_rescue_service.exception.BusinessConflictException;
import com.pawradise.animal_rescue_service.mapper.RescueMissionMapper;
import com.pawradise.animal_rescue_service.mapper.RescueTeamMapper;
import com.pawradise.animal_rescue_service.messaging.config.RabbitMQConfig;
import com.pawradise.animal_rescue_service.messaging.event.AdoptionCompletedEvent;
import com.pawradise.animal_rescue_service.messaging.event.AnimalReadyForAdoptionEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueMissionCompletedEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueReferralRequestedEvent;
import com.pawradise.animal_rescue_service.messaging.publisher.RescueEventPublisher;
import com.pawradise.animal_rescue_service.messaging.service.AsyncRescueEventService;
import com.pawradise.animal_rescue_service.repository.ProcessedAsyncEventRepository;
import com.pawradise.animal_rescue_service.repository.RescueMissionRepository;
import com.pawradise.animal_rescue_service.repository.RescueRequestRepository;
import com.pawradise.animal_rescue_service.repository.RescueTeamRepository;
import com.pawradise.animal_rescue_service.repository.ResourceRequirementRepository;
import com.pawradise.animal_rescue_service.service.RescueMissionService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.SmartMessageConverter;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class RescueAsynchronousFeaturesTest {

    // --- ASYNCHRONE 1 : Producteur RescueMissionCompleted & AnimalReadyForAdoption ---

    @Test
    void completeMission_freesTeamClosesRequestAndPublishesBothEventsWhenReadyForAdoption() {
        RescueRequest request = buildRequest(1L, 10L, "dog", "Tunis", UrgencyLevel.HIGH, RequestStatus.MISSION_CREATED);
        RescueTeam team = buildTeam(2L, "Clinique Vet Tunis", TeamStatus.ON_MISSION);
        RescueMission mission = buildMission(5L, "RES-5", MissionStatus.ON_SITE, request, team);

        List<RescueMissionCompletedEvent> completedEvents = new ArrayList<>();
        List<AnimalReadyForAdoptionEvent> adoptionEvents = new ArrayList<>();

        RescueMissionService service = createMissionService(
                Map.of(5L, mission),
                Map.of(1L, request),
                Map.of(2L, team),
                completedEvents,
                adoptionEvents
        );

        MissionCompleteResponseDTO result = service.completeMission(
                5L,
                new MissionCompleteRequestDTO(MissionOutcome.ANIMAL_SECURED, "Animal stable et soigné", true)
        );

        assertEquals(MissionStatus.COMPLETED, result.mission().status());
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        assertEquals(RequestStatus.CLOSED, request.getStatus());
        assertTrue(result.missionCompletedEventPublished());
        assertTrue(result.adoptionEventPublished());
        assertEquals(1, completedEvents.size());
        assertEquals(1, adoptionEvents.size());
        assertEquals(MissionOutcome.ANIMAL_SECURED, completedEvents.get(0).outcome());
        assertEquals(10L, adoptionEvents.get(0).animalId());
    }

    @Test
    void completeMission_rejectsReadyForAdoptionWhenReferredToVetOrNotFound() {
        RescueRequest request = buildRequest(1L, 10L, "cat", "Tunis", UrgencyLevel.CRITICAL, RequestStatus.MISSION_CREATED);
        RescueTeam team = buildTeam(2L, "Clinique Vet", TeamStatus.ON_MISSION);
        RescueMission mission = buildMission(6L, "RES-6", MissionStatus.ASSIGNED, request, team);

        RescueMissionService service = createMissionService(
                Map.of(6L, mission),
                Map.of(1L, request),
                Map.of(2L, team),
                new ArrayList<>(),
                new ArrayList<>()
        );

        assertThrows(BusinessConflictException.class, () -> service.completeMission(
                6L, new MissionCompleteRequestDTO(MissionOutcome.REFERRED_TO_VET, "Blessure grave", true)));
        assertThrows(BusinessConflictException.class, () -> service.completeMission(
                6L, new MissionCompleteRequestDTO(MissionOutcome.ANIMAL_NOT_FOUND, "Introuvable", true)));
    }

    // --- ASYNCHRONE 2 : Consommateur AdoptionCompleted ---

    @Test
    void handleAdoptionCompleted_closesPendingAndProposedDossiersAndEnforcesIdempotence() {
        RescueRequest pendingReq = buildRequest(1L, 42L, "dog", "Tunis", UrgencyLevel.LOW, RequestStatus.PENDING);
        RescueRequest proposedMissionReq = buildRequest(2L, 42L, "dog", "Ariana", UrgencyLevel.MEDIUM, RequestStatus.MISSION_CREATED);
        RescueMission proposedMission = buildMission(20L, "RES-20", MissionStatus.PROPOSED, proposedMissionReq, null);
        ResourceRequirement reqItem = new ResourceRequirement();
        reqItem.setId(7L);
        reqItem.setItemName("Cage");
        reqItem.setQuantity(1);
        reqItem.setStatus(ResourceStatus.REQUESTED);
        reqItem.setMission(proposedMission);

        List<ProcessedAsyncEvent> processed = new ArrayList<>();
        AsyncRescueEventService asyncService = createAsyncService(
                new ArrayList<>(List.of(pendingReq, proposedMissionReq)),
                new ArrayList<>(List.of(proposedMission)),
                new ArrayList<>(List.of(reqItem)),
                processed
        );

        AdoptionCompletedEvent event = new AdoptionCompletedEvent(9L, 77L, "42", "REF-1", "CAND-5", "2026-12-10");
        asyncService.handleAdoptionCompleted(event);

        assertEquals(RequestStatus.CLOSED, pendingReq.getStatus());
        assertEquals(RequestStatus.CLOSED, proposedMissionReq.getStatus());
        assertEquals(MissionStatus.COMPLETED, proposedMission.getStatus());
        assertEquals(ResourceStatus.REJECTED, reqItem.getStatus());
        assertEquals(1, processed.size());

        // Rejeu du meme message -> idempotence (ne doit pas retraiter ni ajouter une 2e entree)
        asyncService.handleAdoptionCompleted(event);
        assertEquals(1, processed.size());
    }

    // --- ASYNCHRONE 3 : Consommateur RescueReferralRequested ---

    @Test
    void hotzoneBindingAndConversionUseTheLostFoundContract() {
        var config = new RabbitMQConfig();
        var binding = config.hotzoneBinding(config.hotzoneQueue(), config.pawradiseExchange());
        assertEquals("lostfound.lostpet.hotzone", binding.getRoutingKey());
        assertEquals("pawradise.events", binding.getExchange());
        assertEquals(RabbitMQConfig.HOTZONE_QUEUE, binding.getDestination());
        var props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setHeader("__TypeId__", "com.pawradise.lostandfoundservice.event.HotzoneAlertEvent");
        props.setInferredArgumentType(com.pawradise.animal_rescue_service.messaging.event.HotzoneAlertEvent.class);
        String json = """
                {"lostReportId":42,"animalType":"Dog","centroidLatitude":36.8,"centroidLongitude":10.1,
                 "radiusKm":1.1,"sightingsCount":3,"medicalPriority":true,"lastSeenAt":"2026-12-01T10:00:00"}
                """;
        var event = config.messageConverter().fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props));
        assertEquals(42L, assertInstanceOf(com.pawradise.animal_rescue_service.messaging.event.HotzoneAlertEvent.class,
                event).lostReportId());
    }

    @Test
    void hotzoneCreatesOnePendingRequestOnReplay() {
        List<RescueRequest> requests = new ArrayList<>();
        var service = createAsyncService(requests, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        var alert = new com.pawradise.animal_rescue_service.messaging.event.HotzoneAlertEvent(
                44L, "Milo", "Cat", null, null, null, null, null, 36.8, 10.1,
                2.0, 3, LocalDateTime.now().minusHours(1), LocalDateTime.now(), true, null, "owner");
        service.handleHotzone(alert);
        service.handleHotzone(alert);
        assertEquals(1, requests.size());
        assertEquals(44L, requests.get(0).getSourceReportId());
        assertEquals(RequestStatus.PENDING, requests.get(0).getStatus());
    }

    @Test
    void handleRescueReferralRequested_escalatesCriticalAndDiscardsDuplicates() {
        List<RescueRequest> requests = new ArrayList<>();
        List<RescueMission> missions = new ArrayList<>();
        List<ProcessedAsyncEvent> processed = new ArrayList<>();

        AsyncRescueEventService asyncService = createAsyncService(
                requests, missions, new ArrayList<>(), processed);

        RescueReferralRequestedEvent criticalEvent = new RescueReferralRequestedEvent(
                300L, 99L, "dog", "Labrador", "Beige",
                "Chien victime d'accident de voiture avec saignement", null,
                "Ariana", "Rue Ibn Khaldoun, Ariana", "Hiba", "20111222", true, LocalDateTime.now()
        );

        asyncService.handleRescueReferralRequested(criticalEvent);

        assertEquals(1, requests.size());
        assertEquals(UrgencyLevel.CRITICAL, requests.get(0).getUrgencyLevel());
        assertEquals(RequestStatus.MISSION_CREATED, requests.get(0).getStatus());
        assertEquals(300L, requests.get(0).getSourceReportId());
        assertEquals(99L, requests.get(0).getAnimalId());
        assertEquals(1, missions.size());
        assertEquals(MissionStatus.PROPOSED, missions.get(0).getStatus());
        assertEquals("AUTO-LF-300", missions.get(0).getMissionCode());

        // Nouveau signalement dans la meme zone pour le meme type d'animal -> classe en DISCARDED
        RescueReferralRequestedEvent duplicateZoneEvent = new RescueReferralRequestedEvent(
                301L, null, "dog", null, null,
                "Chien blessé près de la rue Ibn Khaldoun", null,
                "Ariana", "Rue Ibn Khaldoun, Ariana", "Sami", null, true, LocalDateTime.now()
        );
        asyncService.handleRescueReferralRequested(duplicateZoneEvent);

        assertEquals(2, requests.size());
        assertEquals(RequestStatus.DISCARDED, requests.get(1).getStatus());
        assertEquals(1, missions.size());

        // Rejeu idempotent du signalement 300 -> ignore
        asyncService.handleRescueReferralRequested(criticalEvent);
        assertEquals(2, requests.size());
    }

    @Test
    void messageConverter_deserializesForeignTypeIdUsingInferredListenerParameter() {
        RabbitMQConfig config = new RabbitMQConfig();
        SmartMessageConverter converter = (SmartMessageConverter) config.messageConverter();

        String json = """
                {
                  "annonceId": 5,
                  "candidatureId": 12,
                  "idAnimal": "10",
                  "idRefuge": "REF-1",
                  "idCandidat": "USER-9",
                  "dateAdoption": "2026-12-10"
                }
                """;
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setHeader("__TypeId__", "tn.esprit.adoption.event.AdoptionCompletedEvent");
        props.setInferredArgumentType(AdoptionCompletedEvent.class);
        Message msg = new Message(json.getBytes(StandardCharsets.UTF_8), props);

        Object converted = converter.fromMessage(msg);
        assertInstanceOf(AdoptionCompletedEvent.class, converted);
        AdoptionCompletedEvent evt = (AdoptionCompletedEvent) converted;
        assertEquals(12L, evt.candidatureId());
        assertEquals("10", evt.idAnimal());

        // Verifie aussi avec un __TypeId__ inconnu mais inferredArgumentType positionne par @RabbitListener
        MessageProperties unknownTypeProps = new MessageProperties();
        unknownTypeProps.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        unknownTypeProps.setHeader("__TypeId__", "com.other.UnknownEvent");
        unknownTypeProps.setInferredArgumentType(AdoptionCompletedEvent.class);
        Object convertedInferred = converter.fromMessage(
                new Message(json.getBytes(StandardCharsets.UTF_8), unknownTypeProps));
        assertInstanceOf(AdoptionCompletedEvent.class, convertedInferred);
    }

    // --- Helpers sans Mockito ---

    private RescueMissionService createMissionService(
            Map<Long, RescueMission> missions,
            Map<Long, RescueRequest> requests,
            Map<Long, RescueTeam> teams,
            List<RescueMissionCompletedEvent> completedEvents,
            List<AnimalReadyForAdoptionEvent> adoptionEvents) {
        Map<Long, RescueMission> mutableMissions = new HashMap<>(missions);
        Map<Long, RescueRequest> mutableRequests = new HashMap<>(requests);
        Map<Long, RescueTeam> mutableTeams = new HashMap<>(teams);

        RescueMissionRepository missionRepo = stub(RescueMissionRepository.class, (m, args) -> {
            if ("findById".equals(m)) return Optional.ofNullable(mutableMissions.get(args[0]));
            if ("save".equals(m)) {
                RescueMission entity = (RescueMission) args[0];
                mutableMissions.put(entity.getId(), entity);
                return entity;
            }
            throw new UnsupportedOperationException(m);
        });
        RescueRequestRepository reqRepo = stub(RescueRequestRepository.class, (m, args) -> {
            if ("save".equals(m)) {
                RescueRequest entity = (RescueRequest) args[0];
                mutableRequests.put(entity.getId(), entity);
                return entity;
            }
            throw new UnsupportedOperationException(m);
        });
        RescueTeamRepository teamRepo = stub(RescueTeamRepository.class, (m, args) -> {
            if ("save".equals(m)) {
                RescueTeam entity = (RescueTeam) args[0];
                mutableTeams.put(entity.getId(), entity);
                return entity;
            }
            throw new UnsupportedOperationException(m);
        });
        VetCareClient vetCareClient = stub(VetCareClient.class, (m, args) -> null);
        RescueEventPublisher publisher = new RescueEventPublisher(null) {
            @Override
            public void publishMissionCompleted(RescueMissionCompletedEvent event) {
                completedEvents.add(event);
            }

            @Override
            public void publishAnimalReadyForAdoption(AnimalReadyForAdoptionEvent event) {
                adoptionEvents.add(event);
            }
        };

        return new RescueMissionService(
                missionRepo, reqRepo, teamRepo,
                new RescueMissionMapper(), new RescueTeamMapper(), vetCareClient, publisher);
    }

    private AsyncRescueEventService createAsyncService(
            List<RescueRequest> requests,
            List<RescueMission> missions,
            List<ResourceRequirement> resources,
            List<ProcessedAsyncEvent> processed) {

        RescueRequestRepository reqRepo = stub(RescueRequestRepository.class, (m, args) -> {
            if ("existsBySourceReportIdAndStatusIn".equals(m)) {
                Long reportId = (Long) args[0];
                @SuppressWarnings("unchecked")
                Collection<RequestStatus> statuses = (Collection<RequestStatus>) args[1];
                return requests.stream()
                        .anyMatch(r -> reportId.equals(r.getSourceReportId()) && statuses.contains(r.getStatus()));
            }
            if ("findByAnimalIdAndStatusIn".equals(m)) {
                Long animalId = (Long) args[0];
                @SuppressWarnings("unchecked")
                Collection<RequestStatus> statuses = (Collection<RequestStatus>) args[1];
                return requests.stream()
                        .filter(r -> animalId.equals(r.getAnimalId()) && statuses.contains(r.getStatus()))
                        .toList();
            }
            if ("findByAnimalTypeIgnoreCaseAndStatusIn".equals(m)) {
                String type = (String) args[0];
                @SuppressWarnings("unchecked")
                Collection<RequestStatus> statuses = (Collection<RequestStatus>) args[1];
                return requests.stream()
                        .filter(r -> r.getAnimalType() != null && r.getAnimalType().equalsIgnoreCase(type)
                                && statuses.contains(r.getStatus()))
                        .toList();
            }
            if ("save".equals(m)) {
                RescueRequest r = (RescueRequest) args[0];
                if (r.getId() == null) {
                    r.setId((long) (requests.size() + 1));
                    requests.add(r);
                }
                return r;
            }
            throw new UnsupportedOperationException(m);
        });

        RescueMissionRepository missionRepo = stub(RescueMissionRepository.class, (m, args) -> {
            if ("findByRequestId".equals(m)) {
                Long reqId = (Long) args[0];
                return missions.stream()
                        .filter(ms -> ms.getRequest() != null && reqId.equals(ms.getRequest().getId()))
                        .findFirst();
            }
            if ("save".equals(m)) {
                RescueMission ms = (RescueMission) args[0];
                if (ms.getId() == null) {
                    ms.setId((long) (missions.size() + 1));
                    missions.add(ms);
                }
                return ms;
            }
            throw new UnsupportedOperationException(m);
        });

        ResourceRequirementRepository resourceRepo = stub(ResourceRequirementRepository.class, (m, args) -> {
            if ("findByMissionId".equals(m)) {
                Long missionId = (Long) args[0];
                return resources.stream()
                        .filter(r -> r.getMission() != null && missionId.equals(r.getMission().getId()))
                        .toList();
            }
            if ("save".equals(m)) {
                return args[0];
            }
            throw new UnsupportedOperationException(m);
        });

        ProcessedAsyncEventRepository processedRepo = stub(ProcessedAsyncEventRepository.class, (m, args) -> {
            if ("existsByEventKey".equals(m)) {
                String key = (String) args[0];
                return processed.stream().anyMatch(e -> key.equals(e.getEventKey()));
            }
            if ("save".equals(m)) {
                ProcessedAsyncEvent e = (ProcessedAsyncEvent) args[0];
                processed.add(e);
                return e;
            }
            throw new UnsupportedOperationException(m);
        });

        return new AsyncRescueEventService(reqRepo, missionRepo, resourceRepo, processedRepo);
    }

    @SuppressWarnings("unchecked")
    private <T> T stub(Class<T> iface, BiFunction<String, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> handler.apply(method.getName(), args)
        );
    }

    private RescueRequest buildRequest(
            Long id, Long animalId, String type, String addr, UrgencyLevel urgency, RequestStatus status) {
        RescueRequest req = new RescueRequest();
        req.setId(id);
        req.setAnimalId(animalId);
        req.setAnimalType(type);
        req.setReporterName("Testeur");
        req.setDescription("Description test");
        req.setLocationAddress(addr);
        req.setUrgencyLevel(urgency);
        req.setStatus(status);
        req.triage();
        return req;
    }

    private RescueTeam buildTeam(Long id, String name, TeamStatus status) {
        RescueTeam team = new RescueTeam();
        team.setId(id);
        team.setName(name);
        team.setType(TeamType.VET);
        team.setStatus(status);
        team.setBaseZone("Tunis");
        team.setRating(4.8);
        return team;
    }

    private RescueMission buildMission(
            Long id, String code, MissionStatus status, RescueRequest request, RescueTeam team) {
        RescueMission mission = new RescueMission();
        mission.setId(id);
        mission.setMissionCode(code);
        mission.setStatus(status);
        mission.setRequest(request);
        mission.setTeam(team);
        return mission;
    }
}
