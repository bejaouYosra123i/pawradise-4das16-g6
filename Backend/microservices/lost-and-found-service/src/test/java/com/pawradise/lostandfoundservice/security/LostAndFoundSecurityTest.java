package com.pawradise.lostandfoundservice.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LostAndFoundSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    private JwtAuthenticationToken auth(String subject, String username, String... roles) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", subject);
        claims.put("preferred_username", username);
        claims.put("realm_access", Map.of("roles", List.of(roles)));
        Instant now = Instant.now();
        Jwt jwt = new Jwt("test-token", now, now.plusSeconds(300),
                Map.of("alg", "RS256"), claims);
        return (JwtAuthenticationToken) jwtAuthenticationConverter.convert(jwt);
    }

    @Test
    void userCannotPerformStaffActions() throws Exception {
        var user = SecurityMockMvcRequestPostProcessors.authentication(auth("person", "test", "USER"));
        for (String path : List.of("/api/claims/1/accept", "/api/claims/1/reject",
                "/api/matches/1/confirm", "/api/matches/1/reject", "/api/reports/1/handover")) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path).with(user))
                    .andExpect(status().isForbidden());
        }
        for (String path : List.of("/api/claims/1/verify", "/api/found-reports/1/transfer-to-adoption")) {
            mockMvc.perform(post(path).with(user)).andExpect(status().isForbidden());
        }
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void subjectControlsOwnershipAndOnlyBusinessActionsCanCompleteRecovery() throws Exception {
        var owner = SecurityMockMvcRequestPostProcessors.authentication(auth("person", "test", "USER"));
        var other = SecurityMockMvcRequestPostProcessors.authentication(auth("other", "other", "USER"));
        String body = """
                {"animalType":"Dog","reporterId":"other","adoptionListingId":987,"status":"CLAIMED"}
                """;
        String response = mockMvc.perform(post("/api/found-reports").with(owner)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.reporterId").value("person"))
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.inAdoption").value(false))
                .andReturn().getResponse().getContentAsString();
        long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).get("id").asLong();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/found-reports/" + id)
                .with(other).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        String path = "/api/reports/" + id + "/status";
        for (String state : List.of("MATCHED", "CLAIMED", "RECOVERED")) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path).with(owner)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + state + "\"}"))
                    .andExpect(status().isConflict());
        }
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path).with(owner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.closureReason").value("MANUAL"));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void claimsAndEvidenceArePrivateAndUseAuthenticatedIdentity() throws Exception {
        var person = SecurityMockMvcRequestPostProcessors.authentication(auth("subject", "person", "USER"));
        var stranger = SecurityMockMvcRequestPostProcessors.authentication(auth("other", "other", "USER"));
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var report = mockMvc.perform(post("/api/found-reports").with(stranger)
                .contentType(MediaType.APPLICATION_JSON).content("{\"animalType\":\"Cat\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String base = "/api/reports/" + mapper.readTree(report.getContentAsString()).get("id").asLong();
        var claim = mockMvc.perform(post(base + "/claims").with(person).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"claimantId":"other","evidences":[{"type":"PHOTO","fileUrl":"proof.jpg"}]}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.claimantId").value("subject"))
                .andReturn().getResponse();
        var row = mapper.readTree(claim.getContentAsString());
        mockMvc.perform(get(base + "/claims").with(stranger)).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/claims/" + row.get("id")).with(stranger)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/evidences/" + row.at("/evidences/0/id")).with(stranger)).andExpect(status().isForbidden());
        mockMvc.perform(post(base + "/sightings").with(person).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"observerId":"other","latitude":36.8,"longitude":10.1,"evidences":[{"type":"PHOTO","fileUrl":"cat.jpg"}]}
                        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.observerId").value("subject"))
                .andExpect(jsonPath("$.evidences[0].fileUrl").value("cat.jpg"));
    }

    @Test
    void noTokenIsRejectedWithJson401() throws Exception {
        mockMvc.perform(get("/api/lost-reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void userTokenOnDeleteLostReportReturnsJson403() throws Exception {
        mockMvc.perform(delete("/api/lost-reports/999999")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(auth("u1", "testuser", "USER"))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void userTokenOnDeleteFoundReportReturnsJson403() throws Exception {
        mockMvc.perform(delete("/api/found-reports/999999")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(auth("u1", "testuser", "USER"))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void adminTokenOnDeleteLostReportIsNot401Or403() throws Exception {
        int status = mockMvc.perform(delete("/api/lost-reports/999999")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(
                                auth("a1", "adminuser", "ADMIN", "USER"))))
                .andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void adminTokenOnDeleteFoundReportIsNot401Or403() throws Exception {
        int status = mockMvc.perform(delete("/api/found-reports/999999")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(
                                auth("a1", "adminuser", "ADMIN", "USER"))))
                .andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void userTokenOnGetListReturns200() throws Exception {
        mockMvc.perform(get("/api/lost-reports")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(auth("u1", "testuser", "USER"))))
                .andExpect(status().isOk());
    }

    @Test
    void publicEndpointsAndUploadGetArePermitted() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        // Uploaded images are loaded via plain <img src>: permitted (404 because no such file).
        mockMvc.perform(get("/api/uploads/0123456789abcdef0123456789abcdef.jpg"))
                .andExpect(status().isNotFound());
    }

    @Test
    void applicationPortRejectsActuatorEvenForAdmins() throws Exception {
        for (String path : List.of("prometheus", "env", "beans", "metrics", "loggers", "mappings")) {
            mockMvc.perform(get("/actuator/" + path)
                            .with(SecurityMockMvcRequestPostProcessors.authentication(auth("a1", "admin", "ADMIN"))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void uploadPostStillRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/uploads"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void converterMapsRealmAccessRolesToRoleAuthorities() {
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"),
                Map.of("realm_access", Map.of("roles", List.of("USER", "ADMIN", "LOSTFOUND_SERVICE"))));

        JwtAuthenticationToken result = (JwtAuthenticationToken) jwtAuthenticationConverter.convert(jwt);

        // Spring Security 7 also adds FACTOR_BEARER automatically; check the ROLE_ authorities.
        assertThat(result.getAuthorities().stream()
                .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_")))
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN", "ROLE_LOSTFOUND_SERVICE");
        assertThat(result.getToken()).isSameAs(jwt);
    }
}
