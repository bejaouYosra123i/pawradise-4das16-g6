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
