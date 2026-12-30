package tn.esprit.adoption;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.adoption.config.SecurityConfig;
import tn.esprit.adoption.controller.CandidatureController;
import tn.esprit.adoption.service.CandidatureService;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CandidatureController.class)
@Import(SecurityConfig.class)
class LostFoundAdoptionAccessTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean CandidatureService service;

    @Test
    void userMayApplyButCannotCreateListings() throws Exception {
        when(decoder.decode("fixture")).thenReturn(Jwt.withTokenValue("fixture").header("alg", "RS256")
                .subject("person").claim("realm_access", Map.of("roles", List.of("USER"))).build());
        mvc.perform(post("/api/annonces/7/candidatures").header("Authorization", "Bearer fixture")
                        .contentType("application/json").content("""
                                {"idCandidat":"someone-else","message":"I would like to adopt this animal"}
                                """)).andExpect(status().isCreated());
        org.mockito.Mockito.verify(service).create(org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.argThat(data -> "person".equals(data.getIdCandidat())));
        mvc.perform(post("/api/annonces").header("Authorization", "Bearer fixture"))
                .andExpect(status().isForbidden());
    }
}
