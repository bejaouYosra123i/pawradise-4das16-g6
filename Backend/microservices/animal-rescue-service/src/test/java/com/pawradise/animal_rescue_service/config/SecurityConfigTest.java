package com.pawradise.animal_rescue_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityConfigTest.ProtectedEndpoint.class)
@Import({
        SecurityConfig.class,
        SecurityConfigTest.JwtDecoderTestConfiguration.class,
        SecurityConfigTest.ProtectedEndpoint.class
})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecurityConfig securityConfig;

    @Test
    void rejectsApiRequestsWithoutJwt() throws Exception {
        mockMvc.perform(get("/api/test"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsApiRequestsWithJwtAndMapsRealmRoles() throws Exception {
        mockMvc.perform(get("/api/test")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_RESCUE_SERVICE"))))
                .andExpect(status().isOk());

        Jwt token = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .claim("realm_access", Map.of("roles", List.of("RESCUE_SERVICE")))
                .build();

        assertThat(securityConfig.jwtAuthenticationConverter()
                .convert(token)
                .getAuthorities())
                .extracting("authority")
                .contains("ROLE_RESCUE_SERVICE");
    }

    @Test
    void appliesPublicMissionAndRoleProtectedRequestRules() throws Exception {
        mockMvc.perform(get("/api/rescue/missions"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/rescue/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rescue/requests")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/rescue/requests")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_RESCUE_SERVICE"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rescue/requests")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @RestController
    public static class ProtectedEndpoint {

        @GetMapping("/api/test")
        String protectedEndpoint() {
            return "ok";
        }

        @GetMapping("/api/rescue/missions")
        String listMissions() {
            return "missions";
        }

        @GetMapping("/api/rescue/requests")
        String listRequests() {
            return "requests";
        }

        @PostMapping("/api/rescue/requests")
        String createRequest() {
            return "created";
        }
    }

    @TestConfiguration
    static class JwtDecoderTestConfiguration {

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                throw new UnsupportedOperationException("Mock JWTs bypass the decoder in these tests");
            };
        }
    }
}
