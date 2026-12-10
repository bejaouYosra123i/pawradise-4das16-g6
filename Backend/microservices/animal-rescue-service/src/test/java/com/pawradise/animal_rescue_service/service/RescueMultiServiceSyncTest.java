package com.pawradise.animal_rescue_service.service;

import com.pawradise.animal_rescue_service.client.DonationClient;
import com.pawradise.animal_rescue_service.client.MarketplaceClient;
import com.pawradise.animal_rescue_service.client.VetCareClient;
import com.pawradise.animal_rescue_service.client.dto.DonationInventoryItemDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationPageResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestCreateDTO;
import com.pawradise.animal_rescue_service.client.dto.DonationResourceRequestResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderItemDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderRequestDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceOrderResponseDTO;
import com.pawradise.animal_rescue_service.client.dto.MarketplaceProductDTO;
import com.pawradise.animal_rescue_service.client.dto.VetMedicalRecordDTO;
import com.pawradise.animal_rescue_service.client.dto.VetVaccinationStatusDTO;
import com.pawradise.animal_rescue_service.dto.HybridProcurementRequestDTO;
import com.pawradise.animal_rescue_service.dto.HybridProcurementResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionDispatchRequestDTO;
import com.pawradise.animal_rescue_service.dto.MissionDispatchResponseDTO;
import com.pawradise.animal_rescue_service.dto.MissionResourceItemRequestDTO;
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

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class RescueMultiServiceSyncTest {

    // --- MULTI-MS 1 : VetCare + Donation (dispatchMission) ---

    @Test
    void dispatchMission_coordinatesVetCareAndDonationInOneOperation() {
        RescueRequest req = buildRequest(1L, 10L, "dog", "Ariana", UrgencyLevel.CRITICAL);
        RescueMission mission = buildMission(20L, "RES-DISPATCH-20", MissionStatus.PROPOSED, req, null);
        RescueTeam nearVet = buildTeam(2L, "Vet Ariana", TeamType.VET, "Ariana", 4.1);

        DonationResourceDTO cage = new DonationResourceDTO("res-1", "Cage de transport", "Transport", "unité", true);
        DonationInventoryItemDTO stock = new DonationInventoryItemDTO("inv-1", cage, 5, 2, "Tunis");

        AtomicReference<DonationResourceRequestCreateDTO> donationPayload = new AtomicReference<>();

        MissionOrchestrationService orchestration = buildOrchestration(
                Map.of(20L, mission),
                Map.of(2L, nearVet),
                new ArrayList<>(),
                healthyOrRiskyVetCare(true),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        return new DonationPageResponseDTO<>(List.of(cage), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        return new DonationPageResponseDTO<>(List.of(stock), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        return new DonationPageResponseDTO<>(List.of(), 1, 100, 0L);
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        donationPayload.set(request);
                        return new DonationResourceRequestResponseDTO(
                                "don-req-20", request.requesterType(), request.requesterId(),
                                request.rescueMissionId(), request.items(), request.priority(),
                                request.note(), "PENDING", null, null);
                    }
                },
                noOpMarketplace()
        );

        MissionDispatchResponseDTO response = orchestration.dispatchMission(
                20L, new MissionDispatchRequestDTO(null, "Urgence terrain"));

        assertEquals(MissionStatus.ASSIGNED, response.assignment().mission().status());
        assertEquals("NEAREST_VET_URGENT", response.assignment().selectionStrategy());
        assertTrue(response.assignment().medicalRisk());
        assertEquals("don-req-20", response.logistics().donationRequestId());
        assertEquals("URGENT", response.logistics().computedPriority());
        assertTrue(donationPayload.get().note().contains("Protocole VetCare"));
    }

    @Test
    void dispatchMission_throwsWhenDonationStockInsufficient() {
        RescueRequest req = buildRequest(1L, 10L, "dog", "Ariana", UrgencyLevel.HIGH);
        RescueMission mission = buildMission(21L, "RES-DISPATCH-21", MissionStatus.PROPOSED, req, null);
        RescueTeam nearVet = buildTeam(2L, "Vet Ariana", TeamType.VET, "Ariana", 4.5);

        DonationResourceDTO cage = new DonationResourceDTO("res-1", "Cage de transport", "Transport", "unité", true);
        DonationInventoryItemDTO emptyStock = new DonationInventoryItemDTO("inv-1", cage, 0, 2, "Tunis");

        MissionOrchestrationService orchestration = buildOrchestration(
                Map.of(21L, mission),
                Map.of(2L, nearVet),
                new ArrayList<>(),
                healthyOrRiskyVetCare(false),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        return new DonationPageResponseDTO<>(List.of(cage), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        return new DonationPageResponseDTO<>(List.of(emptyStock), 1, 100, 1L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        return new DonationPageResponseDTO<>(List.of(), 1, 100, 0L);
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        throw new AssertionError("Ne doit pas créer la demande");
                    }
                },
                noOpMarketplace()
        );

        assertThrows(BusinessConflictException.class, () -> orchestration.dispatchMission(21L, null));
    }

    // --- MULTI-MS 2 : Donation + Marketplace (procureResourcesHybrid) ---

    @Test
    void procureResourcesHybrid_usesDonationWhenInStockAndFallsBackToCheapestMarketplaceProduct() {
        RescueRequest req = buildRequest(1L, 10L, "dog", "Ariana", UrgencyLevel.CRITICAL);
        RescueTeam team = buildTeam(5L, "Vet Ariana", TeamType.VET, "Ariana", 4.6);
        RescueMission mission = buildMission(30L, "RES-HYB-30", MissionStatus.ASSIGNED, req, team);

        DonationResourceDTO cage = new DonationResourceDTO("res-cage", "Cage de transport", "Transport", "unité", true);
        DonationInventoryItemDTO cageStock = new DonationInventoryItemDTO("inv-cage", cage, 5, 2, "Tunis");

        MarketplaceProductDTO expensiveFood = new MarketplaceProductDTO(
                101L, "Croquettes Chien Premium", "Sac 5kg", new BigDecimal("45.00"),
                null, "DOG", 10, true, false, 1L, "Shop A", 1L, "Nutrition");
        MarketplaceProductDTO cheaperFood = new MarketplaceProductDTO(
                102L, "Croquettes Chien", "Sac 5kg", new BigDecimal("28.50"),
                null, "DOG", 8, true, false, 2L, "Shop B", 1L, "Nutrition");

        AtomicReference<MarketplaceOrderRequestDTO> capturedOrder = new AtomicReference<>();

        ResourceRequirementService resourceService = buildResourceService(
                Map.of(30L, mission),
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
                        return new DonationResourceRequestResponseDTO(
                                "don-hyb-30", request.requesterType(), request.requesterId(),
                                request.rescueMissionId(), request.items(), request.priority(),
                                request.note(), "PENDING", null, null);
                    }
                },
                new MarketplaceClient() {
                    @Override
                    public List<MarketplaceProductDTO> searchProducts(String targetAnimal, String search) {
                        assertNull(targetAnimal);
                        assertEquals("Croquettes Chien", search);
                        return List.of(expensiveFood, cheaperFood);
                    }

                    @Override
                    public MarketplaceOrderResponseDTO createDirectOrder(MarketplaceOrderRequestDTO request) {
                        capturedOrder.set(request);
                        return new MarketplaceOrderResponseDTO(
                                700L, request.userId(), "PENDING", new BigDecimal("57.00"),
                                request.shippingAddress(), null,
                                List.of(new MarketplaceOrderItemDTO(102L, "Croquettes Chien", 2L,
                                        new BigDecimal("28.50"), 2, new BigDecimal("57.00"))),
                                "PENDING", "TRK-700");
                    }
                }
        );

        HybridProcurementResponseDTO result = resourceService.procureResourcesHybrid(
                30L,
                new HybridProcurementRequestDTO(
                        List.of(
                                new MissionResourceItemRequestDTO("Cage de transport", 1),
                                new MissionResourceItemRequestDTO("Croquettes Chien", 2)
                        ),
                        "CASH_ON_DELIVERY",
                        "Approvisionnement complet"
                )
        );

        assertEquals("don-hyb-30", result.donationRequestId());
        assertEquals("URGENT", result.donationPriority());
        assertEquals(700L, result.marketplaceOrderId());
        assertEquals("TRK-700", result.marketplaceTrackingNumber());
        assertEquals(new BigDecimal("57.00"), result.marketplaceTotalAmount());
        assertEquals(2, result.requirements().size());
        assertEquals(ResourceStatus.REQUESTED, result.requirements().get(0).status());
        assertEquals(ResourceStatus.ALLOCATED, result.requirements().get(1).status());

        assertEquals(102L, capturedOrder.get().items().get(0).productId());
        assertEquals(2, capturedOrder.get().items().get(0).quantity());
    }

    @Test
    void procureResourcesHybrid_doesNotWriteDonationIfMarketplaceItemNotFoundAndMaps503() {
        RescueRequest req = buildRequest(1L, 10L, "cat", "Tunis", UrgencyLevel.MEDIUM);
        RescueTeam team = buildTeam(5L, "Vet Tunis", TeamType.VET, "Tunis", 4.8);
        RescueMission mission = buildMission(31L, "RES-HYB-31", MissionStatus.ASSIGNED, req, team);

        DonationResourceDTO cage = new DonationResourceDTO("res-cage", "Cage de transport", "Transport", "unité", true);
        DonationInventoryItemDTO cageStock = new DonationInventoryItemDTO("inv-cage", cage, 5, 2, "Tunis");

        AtomicInteger donationWrites = new AtomicInteger(0);

        ResourceRequirementService notFoundService = buildResourceService(
                Map.of(31L, mission),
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
                        donationWrites.incrementAndGet();
                        return null;
                    }
                },
                new MarketplaceClient() {
                    @Override
                    public List<MarketplaceProductDTO> searchProducts(String targetAnimal, String search) {
                        return List.of();
                    }

                    @Override
                    public MarketplaceOrderResponseDTO createDirectOrder(MarketplaceOrderRequestDTO request) {
                        throw new AssertionError("Ne doit pas commander");
                    }
                }
        );

        // Article 1 dispo dans Donation, article 2 inexistant partout -> 404 AVANT toute ecriture
        assertThrows(ResourceNotFoundException.class, () -> notFoundService.procureResourcesHybrid(
                31L,
                new HybridProcurementRequestDTO(
                        List.of(
                                new MissionResourceItemRequestDTO("Cage de transport", 1),
                                new MissionResourceItemRequestDTO("Produit Introuvable", 1)
                        ),
                        null, null)));
        assertEquals(0, donationWrites.get());

        // Si Marketplace est down (503) -> 503 Service Unavailable
        ResourceRequirementService downMarketplaceService = buildResourceService(
                Map.of(31L, mission),
                new ArrayList<>(),
                new DonationClient() {
                    @Override
                    public DonationPageResponseDTO<DonationResourceDTO> getResources(int limit) {
                        return new DonationPageResponseDTO<>(List.of(), 1, 100, 0L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationInventoryItemDTO> getInventory(int limit) {
                        return new DonationPageResponseDTO<>(List.of(), 1, 100, 0L);
                    }

                    @Override
                    public DonationPageResponseDTO<DonationResourceRequestResponseDTO> getRequestsByMission(
                            String rescueMissionId, int limit) {
                        return new DonationPageResponseDTO<>(List.of(), 1, 100, 0L);
                    }

                    @Override
                    public DonationResourceRequestResponseDTO createResourceRequest(
                            DonationResourceRequestCreateDTO request) {
                        return null;
                    }
                },
                new MarketplaceClient() {
                    @Override
                    public List<MarketplaceProductDTO> searchProducts(String targetAnimal, String search) {
                        throw feignError(503);
                    }

                    @Override
                    public MarketplaceOrderResponseDTO createDirectOrder(MarketplaceOrderRequestDTO request) {
                        throw feignError(503);
                    }
                }
        );

        RemoteServiceException ex = assertThrows(RemoteServiceException.class,
                () -> downMarketplaceService.procureResourcesHybrid(
                        31L,
                        new HybridProcurementRequestDTO(
                                List.of(new MissionResourceItemRequestDTO("Croquettes Chat", 1)),
                                null, null)));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    // --- Helpers ---

    private MissionOrchestrationService buildOrchestration(
            Map<Long, RescueMission> missions,
            Map<Long, RescueTeam> teams,
            List<ResourceRequirement> requirements,
            VetCareClient vetCareClient,
            DonationClient donationClient,
            MarketplaceClient marketplaceClient) {
        Map<Long, RescueMission> mutableMissions = new HashMap<>(missions);
        Map<Long, RescueTeam> mutableTeams = new HashMap<>(teams);

        RescueMissionRepository missionRepo = stub(RescueMissionRepository.class, (m, args) -> {
            if ("findById".equals(m)) return Optional.ofNullable(mutableMissions.get(args[0]));
            if ("save".equals(m)) {
                RescueMission ms = (RescueMission) args[0];
                mutableMissions.put(ms.getId(), ms);
                return ms;
            }
            throw new UnsupportedOperationException(m);
        });
        RescueRequestRepository reqRepo = stub(RescueRequestRepository.class, (m, args) -> null);
        RescueTeamRepository teamRepo = stub(RescueTeamRepository.class, (m, args) -> {
            if ("findByStatus".equals(m)) {
                TeamStatus s = (TeamStatus) args[0];
                return mutableTeams.values().stream().filter(t -> t.getStatus() == s).toList();
            }
            if ("save".equals(m)) {
                RescueTeam t = (RescueTeam) args[0];
                mutableTeams.put(t.getId(), t);
                return t;
            }
            throw new UnsupportedOperationException(m);
        });
        RescueEventPublisher noOpPub = new RescueEventPublisher(null) {
            @Override public void publishMissionCompleted(RescueMissionCompletedEvent e) {}
            @Override public void publishAnimalReadyForAdoption(AnimalReadyForAdoptionEvent e) {}
        };

        RescueMissionService missionService = new RescueMissionService(
                missionRepo, reqRepo, teamRepo,
                new RescueMissionMapper(), new RescueTeamMapper(), vetCareClient, noOpPub);

        ResourceRequirementService resourceService = buildResourceService(
                mutableMissions, requirements, donationClient, marketplaceClient);

        return new MissionOrchestrationService(missionService, resourceService);
    }

    private ResourceRequirementService buildResourceService(
            Map<Long, RescueMission> missions,
            List<ResourceRequirement> requirements,
            DonationClient donationClient,
            MarketplaceClient marketplaceClient) {
        RescueMissionRepository missionRepo = stub(RescueMissionRepository.class, (m, args) -> {
            if ("findById".equals(m)) return Optional.ofNullable(missions.get(args[0]));
            throw new UnsupportedOperationException(m);
        });
        ResourceRequirementRepository resourceRepo = stub(ResourceRequirementRepository.class, (m, args) -> {
            if ("findByMissionId".equals(m)) {
                Long id = (Long) args[0];
                return requirements.stream()
                        .filter(r -> r.getMission() != null && id.equals(r.getMission().getId()))
                        .toList();
            }
            if ("save".equals(m)) {
                ResourceRequirement r = (ResourceRequirement) args[0];
                if (r.getId() == null) {
                    r.setId((long) (requirements.size() + 1));
                    requirements.add(r);
                }
                return r;
            }
            throw new UnsupportedOperationException(m);
        });
        return new ResourceRequirementService(
                resourceRepo, missionRepo, new ResourceRequirementMapper(), donationClient, marketplaceClient);
    }

    private VetCareClient healthyOrRiskyVetCare(boolean risky) {
        return new VetCareClient() {
            @Override
            public VetMedicalRecordDTO getMedicalRecord(Long animalId) {
                return risky
                        ? new VetMedicalRecordDTO(1L, animalId, "DEA 1+", "Penicillin", "Asthma", null, null)
                        : new VetMedicalRecordDTO(1L, animalId, "DEA 1+", "None", "None", null, null);
            }

            @Override
            public VetVaccinationStatusDTO getVaccinationStatus(Long animalId) {
                return risky
                        ? new VetVaccinationStatusDTO(animalId, false, List.of("Rabies"), List.of())
                        : new VetVaccinationStatusDTO(animalId, true, List.of(), List.of());
            }
        };
    }

    private MarketplaceClient noOpMarketplace() {
        return stub(MarketplaceClient.class, (m, args) -> List.of());
    }

    @SuppressWarnings("unchecked")
    private <T> T stub(Class<T> iface, BiFunction<String, Object[], Object> handler) {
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
                .status(status).reason("err").request(dummy).headers(Map.of()).build());
    }

    private RescueRequest buildRequest(Long id, Long animalId, String type, String address, UrgencyLevel urgency) {
        RescueRequest req = new RescueRequest();
        req.setId(id);
        req.setAnimalId(animalId);
        req.setAnimalType(type);
        req.setReporterName("Testeur");
        req.setDescription("Urgence");
        req.setLocationAddress(address);
        req.setUrgencyLevel(urgency);
        req.setStatus(RequestStatus.MISSION_CREATED);
        req.triage();
        return req;
    }

    private RescueMission buildMission(
            Long id, String code, MissionStatus status, RescueRequest req, RescueTeam team) {
        RescueMission m = new RescueMission();
        m.setId(id);
        m.setMissionCode(code);
        m.setStatus(status);
        m.setRequest(req);
        m.setTeam(team);
        return m;
    }

    private RescueTeam buildTeam(Long id, String name, TeamType type, String zone, double rating) {
        RescueTeam t = new RescueTeam();
        t.setId(id);
        t.setName(name);
        t.setType(type);
        t.setStatus(TeamStatus.AVAILABLE);
        t.setBaseZone(zone);
        t.setRating(rating);
        return t;
    }
}
