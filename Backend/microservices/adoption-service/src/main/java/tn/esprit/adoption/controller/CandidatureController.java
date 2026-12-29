package tn.esprit.adoption.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import tn.esprit.adoption.entity.Candidature;
import tn.esprit.adoption.entity.StatutCandidature;
import tn.esprit.adoption.service.CandidatureService;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CandidatureController {

    private final CandidatureService service;

    private boolean staff(JwtAuthenticationToken actor) {
        return actor.getAuthorities().stream().anyMatch(a ->
                "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_ADOPTION_SERVICE".equals(a.getAuthority()));
    }

    private String subject(JwtAuthenticationToken actor) {
        String id = actor.getToken().getSubject();
        if (id == null || id.isBlank()) throw new AccessDeniedException("Missing applicant identity");
        return id;
    }

    private void requireApplicant(Long id, JwtAuthenticationToken actor) {
        if (!subject(actor).equals(service.findById(id).getIdCandidat())) {
            throw new AccessDeniedException("Applicant or staff required");
        }
    }

    @PostMapping("/annonces/{annonceId}/candidatures")
    @ResponseStatus(HttpStatus.CREATED)
    public Candidature create(@PathVariable Long annonceId, @Valid @RequestBody Candidature data, JwtAuthenticationToken actor) {
        // Lost & Found compares the approved applicant to the verified Keycloak subject.
        if (!staff(actor)) data.setIdCandidat(subject(actor));
        return service.create(annonceId, data);
    }

    @GetMapping("/candidatures")
    public List<Candidature> getAll() {
        return service.findAll();
    }

    @GetMapping("/annonces/{annonceId}/candidatures")
    public List<Candidature> getByAnnonce(@PathVariable Long annonceId) {
        return service.findByAnnonce(annonceId);
    }

    @GetMapping("/candidatures/{id}")
    public Candidature getById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PatchMapping("/candidatures/{id}")
    public Candidature update(@PathVariable Long id, @RequestBody Candidature data, JwtAuthenticationToken actor) {
        if (!staff(actor)) {
            requireApplicant(id, actor);
            data.setIdCandidat(null);
        }
        return service.update(id, data);
    }

    @PatchMapping("/candidatures/{id}/statut")
    public Candidature changerStatut(@PathVariable Long id, @RequestParam StatutCandidature statut) {
        return service.changerStatut(id, statut);
    }

    @DeleteMapping("/candidatures/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, JwtAuthenticationToken actor) {
        if (!staff(actor)) requireApplicant(id, actor);
        service.delete(id);
    }
}