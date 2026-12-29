package com.pawradise.animal_rescue_service.service;

import com.pawradise.animal_rescue_service.client.DonationClient;
import com.pawradise.animal_rescue_service.client.MarketplaceClient;
import com.pawradise.animal_rescue_service.client.VetCareClient;
import com.pawradise.animal_rescue_service.client.dto.DonationInventoryItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationPageResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationRequestItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestCreateDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.VetMedicalRecordDTO;
import com.pawradise.animal_rescue_service.client.dto.VetVaccinationStatusDTO;
import com.pawradise.animal_rescue_service.dto.MissionLogisticsResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceBatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceItemRequestDTO;
import com.pawradise.animal_rescue_service.dto.RescueAssignmentResponseDTO;
import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.entity.RescueRequest;
import com.pawradise.animal_rescue_service.entity.RescueTeam;
import com.pawradise.animal_rescue_service.entity.ResourceRequirement;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.enums.RequestStatus;
import com.pawradise.animal_rescue_service.enums.ResourceStatus;
import com.pawradise.animal_rescue_service.enums.TeamStatus;
import com.pawradise.animal_rescue_service.enums.TeamType;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import com.pawradise.animal_rescue_service.exception.BusinessConflictException;
import com.pawradise.animal_rescue_service.exception.RemoteServiceException;
import com.pawradise.animal_rescue_service.exception.ResourceNotFoundException;
import com.pawradise.animal_rescue_service.mapper.RescueMissionMapper;
import com.pawradise.animal_rescue_service.mapper.RescueTeamMapper;
import com.pawradise.animal_rescue_service.mapper.ResourceRequirementMapper;
import com.pawradise.animal_rescue_service.messaging.event.AnimalReadyForAdoptionEvent;
import com.pawradise.animal_rescue_service.messaging.event.RescueMissionCompletedEvent;
import com.pawradise.animal_rescue_service.messaging.publisher.RescueEventPublisher;
import com.pawradise.animal_rescue_service.repository.RescueMissionRepository;
import com.pawradise.animal_rescue_service.repository.RescueRequestRepository;
import com.pawradise.animal_rescue_service.repository.RescueTeamRepository;
import com.pawradise.animal_rescue_service.repository.ResourceRequirementRepository;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class RescueSynchronousFeaturesTest {

    // --- FEATURE 1 : VetCare ---

    @Test
    void assignTeam_blocksVolunteerWhenAnimalHasMedicalRisk() {
        RescueRequest req = buildRequest(1L, 10L, UrgencyLevel.MEDIUM, "Tunis");
        RescueMission mission = buildMission(5L, req);
        RescueTeam volunteer = buildTeam(2L, "Equipe Bénévole", TeamType.VOLUNTEER, "Tunis", 4.5);

        RescueMissionService service = createMissionService(
                Map.of(5L, mission),
                Map.of(2L, volunteer),
                new VetCareClient() {
                    @Override
                    public VetMedicalRecordDTO getMedicalRecord(Long animalId) {
                        return new VetMedicalRecordDTO(1L, animalId, "DEA 1.1+", "Penicillin", "Asthma", null, null);
                    }

                    @Override
                    public VetVaccinationStatusDTO getVaccinationStatus(Long animalId) {
                        return new VetVaccinationStatusDTO(animalId, false, List.of("Rabies"), List.of());
                    }
                }
        );

        assertThrows(BusinessConflictException.class, () -> service.assignTeam(5L, 2L));
        assertEquals(TeamStatus.AVAILABLE, volunteer.getStatus());
        assertEquals(MissionStatus.PROPOSED, mission.getStatus());
    }

    @Test
    void smartAssignTeam_picksNearestVetWhenUrgentAndBestRatedWhenModerate() {
        RescueRequest urgentReq = buildRequest(1L, 10L, UrgencyLevel.CRITICAL, "Avenue Habib Bourguiba, Ariana");
        RescueMission urgentMission = buildMission(100L, urgentReq);

        RescueTeam farBestVet = buildTeam(1L, "Clinique Elite Sfax", TeamType.VET, "Sfax", 5.0);
        RescueTeam nearVet = buildTeam(2L, "Clinique Urgence Ariana", TeamType.VET, "Ariana", 4.1);

        VetCareClient healthyVetCare = new VetCareClient() {
            @Override
            public VetMedicalRecordDTO getMedicalRecord(Long animalId) {
                return new VetMedicalRecordDTO(1L, animalId, "DEA 1+", "None", "None", null, null);
            }

            @Override
            public VetVaccinationStatusDTO getVaccinationStatus(Long animalId) {
                return new VetVaccinationStatusDTO(animalId, true, List.of(), List.of());
            }
        };

        RescueMissionService urgentService = createMissionService(
                Map.of(100L, urgentMission),
                Map.of(1L, farBestVet, 2L, nearVet),
                healthyVetCare
        );

        RescueAssignmentResponseDTO urgentResult = urgentService.smartAssignTeam(100L);
        assertEquals("NEAREST_VET_URGENT", urgentResult.selectionStrategy());
        assertEquals(2L, urgentResult.assignedTeam().id());
        assertEquals(MissionStatus.ASSIGNED, urgentResult.mission().status());

        RescueRequest lowReq = buildRequest(2L, 10L, UrgencyLevel.LOW, "Ariana");
        RescueMission lowMission = buildMission(101L, lowReq);
        farBestVet.setStatus(TeamStatus.AVAILABLE);
        nearVet.setStatus(TeamStatus.AVAILABLE);

        RescueMissionService lowService = createMissionService(
                Map.of(101L, lowMission),
                Map.of(1L, farBestVet, 2L, nearVet),
                healthyVetCare
        );

        RescueAssignmentResponseDTO lowResult = lowService.smartAssignTeam(101L);
        assertEquals("BEST_RATED_VET", lowResult.selectionStrategy());
        assertEquals(1L, lowResult.assignedTeam().id());
    }

    @Test
    void assignTeam_returns404WhenVetCareMedicalRecordMissingAnd503WhenServiceDown() {
        RescueRequest req = buildRequest(1L, 999L, UrgencyLevel.MEDIUM, "Tunis");
        RescueMission mission = buildMission(7L, req);
        RescueTeam vet = buildTeam(3L, "Clinique Vet", TeamType.VET, "Tunis", 4.7);

        RescueMissionService missingService = createMissionService(
                Map.of(7L, mission),
                Map.of(3L, vet),
                new VetCareClient() {
                    @Override
                    public VetMedicalRecordDTO getMedicalRecord(Long animalId) {
                        throw feignError(404);
                    }

                    @Override
                    public VetVaccinationStatusDTO getVaccinationStatus(Long animalId) {
                        throw feignError(404);
                    }
                }
        );
        assertThrows(ResourceNotFoundException.class, () -> missingService.assignTeam(7L, 3L));

        RescueMissionService downService = createMissionService(
                Map.of(7L, mission),
                Map.of(3L, vet),
                new VetCareClient() {
                    @Override
                    public VetMedicalRecordDTO getMedicalRecord(Long animalId) {
                        throw feignError(503);
                    }

                    @Override
                    public VetVaccinationStatusDTO getVaccinationStatus(Long animalId) {
                        throw feignError(503);
                    }
                }
        );
        RemoteServiceException unavailableEx =
                assertThrows(RemoteServiceException.class, () -> downService.assignTeam(7L, 3L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailableEx.getStatus());
    }

    // --- FEATURE 2 : Donation ---

    @Test
    void requestResourcesForMission_verifiesStockComputesUrgentPriorityAndCreatesRemoteRequest() {
        RescueRequest req = buildRequest(1L, 10L, UrgencyLevel.CRITICAL, "Tunis");
        RescueMission mission = buildMission(50L, req);
        RescueTeam team = buildTeam(8L, "Equipe Vet Tunis", TeamType.VET, "Tunis", 4.8);
        mission.setTeam(team);
        mission.setStatus(MissionStatus.ASSIGNED);

        DonationResourceDTO cage = new DonationResourceDTO("res-1", "Cage de transport", "Transport", "unité", true);
        DonationInventoryItemDTO cageStock = new DonationInventoryItemDTO("inv-1", cage, 3, 2, "Entrepôt Tunis");
        AtomicReference<DonationResourceRequestCreateDTO> capturedPayload = new AtomicReference<>();

        ResourceRequirementService service = createResourceService(
                Map.of(50L, mission),
                new ArrayList<>(),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        return new DonationPageResponseDTO<>(List.of(cage), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        return new DonationPageResponseDTO<>(List.of(cageStock), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        return new DonationPageResponseDTO<>(List.of(), 1, 100, 0L);
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        capturedPayload.set(request);
                        return new DonationResourceRequestResponseDTO(
                                "req-mongo-1", request.requesterType(), request.requesterId(),
                                request.rescueMissionId(), request.items(), request.priority(),
                                request.note(), "PENDING", null, null);
                    }
                }
        );

        MissionResourceBatchRequestDTO batch = new MissionResourceBatchRequestDTO(
                List.of(new MissionResourceItemRequestDTO("cage de transport", 2)),
                "Besoin urgent"
        );

        MissionLogisticsResponseDTO result = service.requestResourcesForMission(50L, batch);

        assertEquals("req-mongo-1", result.donationRequestId());
        assertEquals("URGENT", result.computedPriority());
        assertEquals(1, result.lowStockWarnings().size());
        assertEquals(1, result.requirements().size());
        assertEquals("res-1", result.requirements().get(0).externalResourceId());

        DonationResourceRequestCreateDTO sent = capturedPayload.get();
        assertNotNull(sent);
        assertEquals("RESCUE_TEAM", sent.requesterType());
        assertEquals("8", sent.requesterId());
        assertEquals("50", sent.rescueMissionId());
        assertEquals("URGENT", sent.priority());
    }

    @Test
    void requestResourcesForMission_rejectsInsufficientStockMissingResourceAndDuplicateRequest() {
        RescueRequest req = buildRequest(1L, 10L, UrgencyLevel.HIGH, "Ariana");
        RescueMission mission = buildMission(51L, req);
        mission.setTeam(buildTeam(8L, "Equipe Vet", TeamType.VET, "Ariana", 4.8));
        mission.setStatus(MissionStatus.ASSIGNED);

        DonationResourceDTO cage = new DonationResourceDTO("res-1", "Cage de transport", "Transport", "unité", true);
        DonationInventoryItemDTO lowStock = new DonationInventoryItemDTO("inv-1", cage, 1, 2, "Entrepôt");
        AtomicReference<List<DonationResourceRequestResponseDTO>> existingRequests =
                new AtomicReference<>(List.of());

        ResourceRequirementService service = createResourceService(
                Map.of(51L, mission),
                new ArrayList<>(),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        return new DonationPageResponseDTO<>(List.of(cage), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        return new DonationPageResponseDTO<>(List.of(lowStock), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        List<DonationResourceRequestResponseDTO> items = existingRequests.get();
                        return new DonationPageResponseDTO<>(items, 1, 100, (long) items.size());
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        throw new AssertionError("Should not create request on validation failure");
                    }
                }
        );

        MissionResourceBatchRequestDTO tooMuch = new MissionResourceBatchRequestDTO(
                List.of(new MissionResourceItemRequestDTO("Cage de transport", 3)), null);
        assertThrows(BusinessConflictException.class,
                () -> service.requestResourcesForMission(51L, tooMuch));

        MissionResourceBatchRequestDTO missing = new MissionResourceBatchRequestDTO(
                List.of(new MissionResourceItemRequestDTO("Produit Inexistant", 1)), null);
        assertThrows(ResourceNotFoundException.class,
                () -> service.requestResourcesForMission(51L, missing));

        existingRequests.set(List.of(new DonationResourceRequestResponseDTO(
                "req-1", "RESCUE_TEAM", "8", "51", List.of(), "HIGH", null, "PENDING", null, null)));
        assertThrows(BusinessConflictException.class,
                () -> service.requestResourcesForMission(51L, tooMuch));
    }

    @Test
    void syncResourcesWithDonation_updatesLocalRequirementsToAllocatedAndParsesMongoId() {
        RescueRequest req = buildRequest(1L, 10L, UrgencyLevel.MEDIUM, "Tunis");
        RescueMission mission = buildMission(52L, req);
        ResourceRequirement localReq = new ResourceRequirement();
        localReq.setId(10L);
        localReq.setItemName("Couverture");
        localReq.setQuantity(2);
        localReq.setStatus(ResourceStatus.REQUESTED);
        localReq.setExternalRequestId("req-mongo-52");
        localReq.setMission(mission);

        ResourceRequirementService service = createResourceService(
                Map.of(52L, mission),
                new ArrayList<>(List.of(localReq)),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        return null;
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        return null;
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        return new DonationPageResponseDTO<>(
                                List.of(new DonationResourceRequestResponseDTO(
                                        "req-mongo-52", "RESCUE_TEAM", "8", "52", List.of(), "NORMAL", null, "APPROVED", null, null)),
                                1, 100, 1L);
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        return null;
                    }
                }
        );

        MissionLogisticsResponseDTO synced = service.syncResourcesWithDonation(52L);
        assertEquals("APPROVED", synced.donationRequestStatus());
        assertEquals(ResourceStatus.ALLOCATED, synced.requirements().get(0).status());

        String mongoJson = """
                {
                  "items": [
                    { "_id": "66a1b2", "name": "Couverture", "unit": "unité", "active": true }
                  ],
                  "page": 1,
                  "limit": 100,
                  "total": 1
                }
                """;
        ObjectMapper mapper = new ObjectMapper();
        var parsed = mapper.readValue(
                mongoJson,
                mapper.getTypeFactory().constructParametricType(DonationPageResponseDTO.class, DonationResourceDTO.class));
        @SuppressWarnings("unchecked")
        DonationPageResponseDTO<DonationResourceDTO> page = (DonationPageResponseDTO<DonationResourceDTO>) parsed;
        assertEquals("66a1b2", page.items().get(0).id());
        assertEquals("Couverture", page.items().get(0).name());
    }

    @Test
    void requestResourcesForMission_returns503WhenDonationServiceUnavailable() {
        RescueRequest req = buildRequest(1L, 10L, UrgencyLevel.MEDIUM, "Tunis");
        RescueMission mission = buildMission(53L, req);
        mission.setTeam(buildTeam(8L, "Equipe Vet", TeamType.VET, "Tunis", 4.8));
        mission.setStatus(MissionStatus.ASSIGNED);

        ResourceRequirementService service = createResourceService(
                Map.of(53L, mission),
                new ArrayList<>(),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        throw feignError(503);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        throw feignError(503);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        throw feignError(503);
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        throw feignError(503);
                    }
                }
        );

        MissionResourceBatchRequestDTO batch = new MissionResourceBatchRequestDTO(
                List.of(new MissionResourceItemRequestDTO("Cage", 1)), null);
        RemoteServiceException ex = assertThrows(
                RemoteServiceException.class,
                () -> service.requestResourcesForMission(53L, batch));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    // --- Helpers sans Mockito (proxies Java purs) ---

    private RescueMissionService createMissionService(
            Map<Long, RescueMission> missions,
            Map<Long, RescueTeam> teams,
            VetCareClient vetCareClient) {
        Map<Long, RescueMission> mutableMissions = new HashMap<>(missions);
        Map<Long, RescueTeam> mutableTeams = new HashMap<>(teams);

        RescueMissionRepository missionRepo = stubRepo(RescueMissionRepository.class, (method, args) -> {
            if ("findById".equals(method)) {
                return Optional.ofNullable(mutableMissions.get(args[0]));
            }
            if ("save".equals(method)) {
                RescueMission m = (RescueMission) args[0];
                mutableMissions.put(m.getId(), m);
                return m;
            }
            throw new UnsupportedOperationException(method);
        });

        RescueRequestRepository requestRepo = stubRepo(RescueRequestRepository.class, (method, args) -> {
            throw new UnsupportedOperationException(method);
        });

        RescueTeamRepository teamRepo = stubRepo(RescueTeamRepository.class, (method, args) -> {
            if ("findById".equals(method)) {
                return Optional.ofNullable(mutableTeams.get(args[0]));
            }
            if ("findByStatus".equals(method)) {
                TeamStatus status = (TeamStatus) args[0];
                return mutableTeams.values().stream().filter(t -> t.getStatus() == status).toList();
            }
            if ("save".equals(method)) {
                RescueTeam t = (RescueTeam) args[0];
                mutableTeams.put(t.getId(), t);
                return t;
            }
            throw new UnsupportedOperationException(method);
        });

        RescueEventPublisher noOpPublisher = new RescueEventPublisher(null) {
            @Override
            public void publishMissionCompleted(RescueMissionCompletedEvent event) {
            }

            @Override
            public void publishAnimalReadyForAdoption(AnimalReadyForAdoptionEvent event) {
            }
        };

        return new RescueMissionService(
                missionRepo, requestRepo, teamRepo, new RescueMissionMapper(), new RescueTeamMapper(), vetCareClient, noOpPublisher);
    }

    private ResourceRequirementService createResourceService(
            Map<Long, RescueMission> missions,
            List<ResourceRequirement> requirements,
            DonationClient donationClient) {
        RescueMissionRepository missionRepo = stubRepo(RescueMissionRepository.class, (method, args) -> {
            if ("findById".equals(method)) {
                return Optional.ofNullable(missions.get(args[0]));
            }
            throw new UnsupportedOperationException(method);
        });

        ResourceRequirementRepository resourceRepo = stubRepo(ResourceRequirementRepository.class, (method, args) -> {
            if ("findByMissionId".equals(method)) {
                Long missionId = (Long) args[0];
                return requirements.stream()
                        .filter(r -> r.getMission() != null && missionId.equals(r.getMission().getId()))
                        .toList();
            }
            if ("save".equals(method)) {
                ResourceRequirement r = (ResourceRequirement) args[0];
                if (r.getId() == null) {
                    r.setId((long) (requirements.size() + 1));
                    requirements.add(r);
                }
                return r;
            }
            throw new UnsupportedOperationException(method);
        });

        MarketplaceClient unusedMarketplace = stubRepo(MarketplaceClient.class, (method, args) -> null);

        return new ResourceRequirementService(
                resourceRepo, missionRepo, new ResourceRequirementMapper(), donationClient, unusedMarketplace);
    }

    @SuppressWarnings("unchecked")
    private <T> T stubRepo(Class<T> iface, BiFunction<String, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> handler.apply(method.getName(), args)
        );
    }

    private FeignException feignError(int status) {
        Request dummy = Request.create(
                Request.HttpMethod.GET, "http://dummy", Map.of(), null, StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("dummy", feign.Response.builder()
                .status(status)
                .reason("error")
                .request(dummy)
                .headers(Map.of())
                .build());
    }

    private RescueRequest buildRequest(Long id, Long animalId, UrgencyLevel urgency, String address) {
        RescueRequest req = new RescueRequest();
        req.setId(id);
        req.setAnimalId(animalId);
        req.setAnimalType("dog");
        req.setReporterName("Testeur");
        req.setDescription("Urgence test");
        req.setLocationAddress(address);
        req.setUrgencyLevel(urgency);
        req.setStatus(RequestStatus.MISSION_CREATED);
        req.triage();
        return req;
    }

    private RescueMission buildMission(Long id, RescueRequest req) {
        RescueMission mission = new RescueMission();
        mission.setId(id);
        mission.setMissionCode("RES-" + id);
        mission.setStatus(MissionStatus.PROPOSED);
        mission.setRequest(req);
        return mission;
    }

    private RescueTeam buildTeam(Long id, String name, TeamType type, String zone, double rating) {
        RescueTeam team = new RescueTeam();
        team.setId(id);
        team.setName(name);
        team.setType(type);
        team.setStatus(TeamStatus.AVAILABLE);
        team.setBaseZone(zone);
        team.setRating(rating);
        return team;
    }
}
