package com.pawradise.animal_rescue_service.controller;

import com.pawradise.animal_rescue_service.client.DonationClient;
import com.pawradise.animal_rescue_service.client.MarketplaceClient;
import com.pawradise.animal_rescue_service.client.VetCareClient;
import com.pawradise.animal_rescue_service.dto.RescueMissionCreateDTO;
import com.pawradise.animal_rescue_service.entity.RescueMission;
import com.pawradise.animal_rescue_service.entity.RescueRequest;
import com.pawradise.animal_rescue_service.entity.RescueTeam;
import com.pawradise.animal_rescue_service.enums.MissionStatus;
import com.pawradise.animal_rescue_service.enums.RequestStatus;
import com.pawradise.animal_rescue_service.enums.TeamStatus;
import com.pawradise.animal_rescue_service.enums.TeamType;
import com.pawradise.animal_rescue_service.enums.UrgencyLevel;
import com.pawradise.animal_rescue_service.exception.BusinessConflictException;
import com.pawradise.animal_rescue_service.exception.GlobalExceptionHandler;
import com.pawradise.animal_rescue_service.exception.RemoteServiceException;
import com.pawradise.animal_rescue_service.exception.ResourceNotFoundException;
import com.pawradise.animal_rescue_service.mapper.RescueMissionMapper;
import com.pawradise.animal_rescue_service.mapper.RescueRequestMapper;
import com.pawradise.animal_rescue_service.mapper.RescueTeamMapper;
import com.pawradise.animal_rescue_service.mapper.ResourceRequirementMapper;
import com.pawradise.animal_rescue_service.messaging.publisher.RescueEventPublisher;
import com.pawradise.animal_rescue_service.repository.RescueMissionRepository;
import com.pawradise.animal_rescue_service.repository.RescueRequestRepository;
import com.pawradise.animal_rescue_service.repository.RescueTeamRepository;
import com.pawradise.animal_rescue_service.repository.ResourceRequirementRepository;
import com.pawradise.animal_rescue_service.service.MissionOrchestrationService;
import com.pawradise.animal_rescue_service.service.RescueMissionService;
import com.pawradise.animal_rescue_service.service.RescueRequestService;
import com.pawradise.animal_rescue_service.service.RescueTeamService;
import com.pawradise.animal_rescue_service.service.ResourceRequirementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RescueControllerAndExceptionHandlerTest {

    private Map<Long, RescueRequest> requests;
    private Map<Long, RescueMission> missions;
    private Map<Long, RescueTeam> teams;
    private RescueMissionService missionService;
    private RescueRequestService requestService;
    private RescueTeamService teamService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        requests = new HashMap<>();
        missions = new HashMap<>();
        teams = new HashMap<>();
        AtomicLong seq = new AtomicLong(100);

        RescueRequestRepository requestRepo = stub(RescueRequestRepository.class, (m, args) -> switch (m) {
            case "findAll" -> List.copyOf(requests.values());
            case "findById" -> Optional.ofNullable(requests.get(args[0]));
            case "save" -> {
                RescueRequest r = (RescueRequest) args[0];
                if (r.getId() == null) r.setId(seq.incrementAndGet());
                if (r.getStatus() == null) r.setStatus(RequestStatus.PENDING);
                if (r.getUrgencyScore() == null && r.getUrgencyLevel() != null) r.triage();
                requests.put(r.getId(), r);
                yield r;
            }
            case "delete" -> {
                RescueRequest r = (RescueRequest) args[0];
                requests.remove(r.getId());
                yield null;
            }
            default -> throw new UnsupportedOperationException(m);
        });

        RescueMissionRepository missionRepo = stub(RescueMissionRepository.class, (m, args) -> switch (m) {
            case "findAll" -> List.copyOf(missions.values());
            case "findById" -> Optional.ofNullable(missions.get(args[0]));
            case "existsByRequestId" -> {
                Long reqId = (Long) args[0];
                yield missions.values().stream()
                        .anyMatch(ms -> ms.getRequest() != null && reqId.equals(ms.getRequest().getId()));
            }
            case "existsByTeamId" -> {
                Long teamId = (Long) args[0];
                yield missions.values().stream()
                        .anyMatch(ms -> ms.getTeam() != null && teamId.equals(ms.getTeam().getId()));
            }
            case "existsByMissionCodeIgnoreCase" -> {
                String code = (String) args[0];
                yield missions.values().stream()
                        .anyMatch(ms -> ms.getMissionCode() != null && ms.getMissionCode().equalsIgnoreCase(code));
            }
            case "existsByMissionCodeIgnoreCaseAndIdNot" -> {
                String code = (String) args[0];
                Long id = (Long) args[1];
                yield missions.values().stream()
                        .anyMatch(ms -> !id.equals(ms.getId()) && ms.getMissionCode() != null
                                && ms.getMissionCode().equalsIgnoreCase(code));
            }
            case "save" -> {
                RescueMission ms = (RescueMission) args[0];
                if (ms.getId() == null) ms.setId(seq.incrementAndGet());
                missions.put(ms.getId(), ms);
                yield ms;
            }
            case "delete" -> {
                RescueMission ms = (RescueMission) args[0];
                missions.remove(ms.getId());
                yield null;
            }
            default -> throw new UnsupportedOperationException(m);
        });

        RescueTeamRepository teamRepo = stub(RescueTeamRepository.class, (m, args) -> switch (m) {
            case "findAll" -> List.copyOf(teams.values());
            case "findById" -> Optional.ofNullable(teams.get(args[0]));
            case "save" -> {
                RescueTeam t = (RescueTeam) args[0];
                if (t.getId() == null) t.setId(seq.incrementAndGet());
                teams.put(t.getId(), t);
                yield t;
            }
            case "delete" -> {
                RescueTeam t = (RescueTeam) args[0];
                teams.remove(t.getId());
                yield null;
            }
            default -> throw new UnsupportedOperationException(m);
        });

        ResourceRequirementRepository resourceRepo = stub(ResourceRequirementRepository.class, (m, args) -> List.of());
        VetCareClient vetCareClient = stub(VetCareClient.class, (m, args) -> {
            throw new RemoteServiceException(HttpStatus.SERVICE_UNAVAILABLE, "VetCare down");
        });
        DonationClient donationClient = stub(DonationClient.class, (m, args) -> null);
        MarketplaceClient marketplaceClient = stub(MarketplaceClient.class, (m, args) -> List.of());
        RescueEventPublisher publisher = new RescueEventPublisher(null);

        missionService = new RescueMissionService(
                missionRepo, requestRepo, teamRepo,
                new RescueMissionMapper(), new RescueTeamMapper(), vetCareClient, publisher);
        requestService = new RescueRequestService(requestRepo, missionRepo, new RescueRequestMapper());
        teamService = new RescueTeamService(teamRepo, missionRepo, new RescueTeamMapper());
        ResourceRequirementService resourceService = new ResourceRequirementService(
                resourceRepo, missionRepo, new ResourceRequirementMapper(), donationClient, marketplaceClient);
        MissionOrchestrationService orchestrationService = new MissionOrchestrationService(missionService, resourceService);

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new RescueRequestController(requestService),
                        new RescueMissionController(missionService, resourceService, orchestrationService),
                        new RescueTeamController(teamService),
                        new ResourceRequirementController(resourceService),
                        new ConflictProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void crudEndpointsReturnExpectedHttpCodesAndValidationErrors() throws Exception {
        mockMvc.perform(post("/api/rescue/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "animalId": 10,
                                  "animalType": "dog",
                                  "reporterName": "Mariem",
                                  "description": "Chien blessé près du parc",
                                  "locationAddress": "Ariana",
                                  "urgencyLevel": "HIGH"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.urgencyScore").value(70))
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/rescue/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "animalType": "",
                                  "reporterName": "",
                                  "description": "",
                                  "locationAddress": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fields.animalType").exists());

        mockMvc.perform(post("/api/rescue/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/rescue/missions/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/rescue/missions/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/test-integrity-conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void rejectsDuplicateMissionCodeAndUnsafeDeletesWith409() throws Exception {
        RescueRequest req = buildRequest(1L, RequestStatus.PENDING);
        requests.put(1L, req);
        RescueTeam team = buildTeam(2L, TeamStatus.AVAILABLE);
        teams.put(2L, team);

        mockMvc.perform(post("/api/rescue/missions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestId": 1,
                                  "missionCode": "RES-2026-01",
                                  "animalCondition": "Stable"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.missionCode").value("RES-2026-01"));

        // Suppression du signalement déjà lié à une mission -> 409
        mockMvc.perform(delete("/api/rescue/requests/1"))
                .andExpect(status().isConflict());

        // Deuxième signalement + code mission dupliqué -> 409
        RescueRequest req2 = buildRequest(3L, RequestStatus.PENDING);
        requests.put(3L, req2);
        mockMvc.perform(post("/api/rescue/missions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestId": 3,
                                  "missionCode": "res-2026-01"
                                }
                                """))
                .andExpect(status().isConflict());

        // Mission assignée -> suppression mission et suppression équipe bloquées en 409
        RescueMission mission = missions.values().iterator().next();
        mission.setStatus(MissionStatus.ASSIGNED);
        mission.setTeam(team);
        team.setStatus(TeamStatus.ON_MISSION);

        mockMvc.perform(delete("/api/rescue/missions/" + mission.getId()))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/rescue/teams/2"))
                .andExpect(status().isConflict());

        // Réaffectation vers une autre demande via PUT -> 409
        mockMvc.perform(put("/api/rescue/missions/" + mission.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestId": 3,
                                  "missionCode": "RES-2026-01"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void deletingProposedMissionRestoresRequestToPending() {
        RescueRequest req = buildRequest(10L, RequestStatus.PENDING);
        requests.put(10L, req);
        var created = missionService.create(new RescueMissionCreateDTO(10L, "RES-DEL-10", "Observation"));
        assertEquals(RequestStatus.MISSION_CREATED, req.getStatus());

        missionService.delete(created.id());

        assertFalse(missions.containsKey(created.id()));
        assertEquals(RequestStatus.PENDING, req.getStatus());
    }

    @Test
    void assignTeamPropagates503WhenVetCareIsDown() throws Exception {
        RescueRequest req = buildRequest(1L, RequestStatus.MISSION_CREATED);
        req.setAnimalId(77L);
        RescueMission mission = new RescueMission();
        mission.setId(15L);
        mission.setMissionCode("RES-503");
        mission.setStatus(MissionStatus.PROPOSED);
        mission.setRequest(req);
        missions.put(15L, mission);
        teams.put(4L, buildTeam(4L, TeamStatus.AVAILABLE));

        mockMvc.perform(post("/api/rescue/missions/15/assign-team/4"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));

        mockMvc.perform(delete("/api/rescue/teams/4"))
                .andExpect(status().isNoContent());
        assertFalse(teams.containsKey(4L));
        assertThrows(ResourceNotFoundException.class, () -> teamService.delete(9999L));

        teams.put(5L, buildTeam(5L, TeamStatus.ON_MISSION));
        assertThrows(BusinessConflictException.class, () -> teamService.delete(5L));
        assertTrue(teams.containsKey(5L));
    }

    @org.springframework.web.bind.annotation.RestController
    static class ConflictProbeController {
        @org.springframework.web.bind.annotation.GetMapping("/api/test-integrity-conflict")
        String triggerIntegrityConflict() {
            throw new DataIntegrityViolationException("duplicate key");
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T stub(Class<T> iface, BiFunction<String, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> handler.apply(method.getName(), args)
        );
    }

    private RescueRequest buildRequest(Long id, RequestStatus status) {
        RescueRequest req = new RescueRequest();
        req.setId(id);
        req.setAnimalType("dog");
        req.setReporterName("Testeur");
        req.setDescription("Urgence test");
        req.setLocationAddress("Tunis");
        req.setUrgencyLevel(UrgencyLevel.HIGH);
        req.setStatus(status);
        req.triage();
        return req;
    }

    private RescueTeam buildTeam(Long id, TeamStatus status) {
        RescueTeam team = new RescueTeam();
        team.setId(id);
        team.setName("Equipe Vet");
        team.setType(TeamType.VET);
        team.setStatus(status);
        team.setBaseZone("Tunis");
        team.setRating(4.8);
        return team;
    }
}
