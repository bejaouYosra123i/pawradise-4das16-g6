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
        mockMvc.perform(post("/api/lost-reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void guestsCanBrowseOnlyPublicReportFields() throws Exception {
        var owner = SecurityMockMvcRequestPostProcessors.authentication(auth("owner", "owner", "USER"));
        String response = mockMvc.perform(post("/api/lost-reports").with(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"animalType":"Dog","city":"Tunis","latitude":36.8,"longitude":10.1,
                     "distinctiveMarks":"secret","description":"private contact","animalId":42}
                    """)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).get("id").asLong();
        for (String path : List.of("/api/reports", "/api/reports/search?city=Tunis", "/api/lost-reports")) {
            mockMvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].city").value("Tunis"))
                    .andExpect(jsonPath("$[0].reporterId").doesNotExist())
                    .andExpect(jsonPath("$[0].latitude").doesNotExist())
                    .andExpect(jsonPath("$[0].longitude").doesNotExist())
                    .andExpect(jsonPath("$[0].distinctiveMarks").doesNotExist())
                    .andExpect(jsonPath("$[0].description").doesNotExist())
                    .andExpect(jsonPath("$[0].animalId").doesNotExist());
        }
        var stranger = SecurityMockMvcRequestPostProcessors.authentication(auth("stranger", "stranger", "USER"));
        mockMvc.perform(get("/api/reports/" + id).with(stranger)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.reporterId").doesNotExist())
                .andExpect(jsonPath("$.latitude").doesNotExist())
                .andExpect(jsonPath("$.distinctiveMarks").doesNotExist());
        mockMvc.perform(get("/api/reports/" + id).with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.reporterId").value("owner"));
        mockMvc.perform(get("/api/reports/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.reporterId").doesNotExist())
                .andExpect(jsonPath("$.latitude").doesNotExist());
        mockMvc.perform(get("/api/lost-reports/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.closureNote").doesNotExist());
        mockMvc.perform(get("/api/reports/nearby").param("lat", "36.8").param("lng", "10.1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/reports/" + id + "/sightings")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/reports/" + id + "/claims")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reports/" + id + "/sightings")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reports/" + id + "/claims")).andExpect(status().isUnauthorized());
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
