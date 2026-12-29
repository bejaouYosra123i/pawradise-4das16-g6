package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.adoption.client.LostAndFoundClient;
import tn.esprit.adoption.dto.ClaimDto;
import tn.esprit.adoption.dto.DonationRequestResponseDto;
import tn.esprit.adoption.dto.ReportDto;
import tn.esprit.adoption.entity.AnnonceAdoption;
import tn.esprit.adoption.entity.Candidature;
import tn.esprit.adoption.entity.StatutCandidature;
import tn.esprit.adoption.event.AdoptionCompletedEvent;
import tn.esprit.adoption.event.AdoptionEventPublisher;
import tn.esprit.adoption.exception.ResourceNotFoundException;
import tn.esprit.adoption.repository.AnnonceAdoptionRepository;
import tn.esprit.adoption.repository.CandidatureRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class CandidatureService {

    private final CandidatureRepository repository;
    private final AnnonceAdoptionRepository annonceRepository;
    private final AdoptionEventPublisher eventPublisher;
    private final RapportResolver rapportResolver;
    private final LostAndFoundClient lostAndFoundClient;
    private final DonationResolver donationResolver;

    /**
     * noRollbackFor : si on clôture l'annonce puis qu'on refuse la candidature (409),
     * la clôture doit quand même être enregistrée.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public Candidature create(Long annonceId, Candidature data) {
        AnnonceAdoption annonce = annonceRepository.findById(annonceId)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce introuvable : " + annonceId));
        if (!annonce.isDisponible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Annonce non disponible");
        }

        verifierRapportLostAndFound(annonce);

        data.setId(null);
        data.setAnnonce(annonce);
        data.setDateDepot(LocalDate.now());
        data.setStatut(StatutCandidature.EN_ATTENTE);
        return repository.save(data);
    }

    /**
     * Synchrone 1-à-1 : avant d'accepter une candidature sur une annonce issue de lost-and-found,
     * on vérifie que le rapport est encore ouvert et sans réclamation de propriétaire.
     * Si lost-and-found est indisponible, on accepte la candidature (on ne bloque pas l'utilisateur).
     */
    private void verifierRapportLostAndFound(AnnonceAdoption annonce) {
        if (!rapportResolver.estLostAndFound(annonce)) {
            return;
        }
        ReportDto rapport = rapportResolver.trouver(annonce);
        if (rapport == null) {
            log.warn("Rapport lost-and-found introuvable pour l'annonce {} : contrôle ignoré", annonce.getId());
            return;
        }

        String motif = null;
        if (estTermine(rapport.status())) {
            motif = "Le rapport lost-and-found est déjà " + rapport.status();
        } else if (aReclamationActive(claimsOuVide(rapport.id()))) {
            motif = "Une réclamation de propriétaire est en cours sur ce rapport";
        }

        if (motif != null) {
            annonce.setDisponible(false);
            annonceRepository.save(annonce);
            throw new ResponseStatusException(HttpStatus.CONFLICT, motif + " : annonce clôturée");
        }
    }

    private List<ClaimDto> claimsOuVide(Long reportId) {
        try {
            List<ClaimDto> claims = lostAndFoundClient.getClaims(reportId);
            return claims == null ? List.of() : claims;
        } catch (Exception e) {
            log.warn("Réclamations illisibles pour le rapport {} : {}", reportId, e.getMessage());
            return List.of();
        }
    }

    private static boolean aReclamationActive(List<ClaimDto> claims) {
        return claims.stream().anyMatch(c -> "PENDING".equals(c.status()) || "ACCEPTED".equals(c.status()));
    }

    private static boolean estTermine(String status) {
        return "CLOSED".equals(status) || "RECOVERED".equals(status);
    }

    @Transactional(readOnly = true)
    public List<Candidature> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Candidature> findByAnnonce(Long annonceId) {
        if (!annonceRepository.existsById(annonceId)) {
            throw new ResourceNotFoundException("Annonce introuvable : " + annonceId);
        }
        return repository.findByAnnonceId(annonceId);
    }

    @Transactional(readOnly = true)
    public Candidature findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature introuvable : " + id));
    }

    public Candidature update(Long id, Candidature data) {
        Candidature existing = findById(id);
        if (data.getIdCandidat() != null) existing.setIdCandidat(data.getIdCandidat());
        if (data.getMessage() != null) existing.setMessage(data.getMessage());
        return repository.save(existing);
    }

    public Candidature changerStatut(Long id, StatutCandidature nouveau) {
        Candidature c = findById(id);
        StatutCandidature actuel = c.getStatut() == null
                ? StatutCandidature.EN_ATTENTE
                : c.getStatut();

        boolean ok = false;
        if (actuel == StatutCandidature.EN_ATTENTE) {
            ok = nouveau == StatutCandidature.EN_EXAMEN
                    || nouveau == StatutCandidature.ANNULEE;
        } else if (actuel == StatutCandidature.EN_EXAMEN) {
            ok = nouveau == StatutCandidature.APPROUVEE
                    || nouveau == StatutCandidature.REFUSEE
                    || nouveau == StatutCandidature.ANNULEE;
        }

        if (!ok) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Transition interdite : " + actuel + " -> " + nouveau);
        }

        if (nouveau == StatutCandidature.APPROUVEE) {
            AnnonceAdoption annonce = c.getAnnonce();
            // Une seule adoption possible par annonce
            if (!annonce.isDisponible()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Annonce déjà clôturée : adoption impossible");
            }
            // Synchrone 1-à-1 : contrôle puis clôture du rapport côté lost-and-found
            synchroniserRapport(annonce);
        }

        c.setStatut(nouveau);
        Candidature saved = repository.save(c);

        if (nouveau == StatutCandidature.APPROUVEE) {
            AnnonceAdoption annonce = saved.getAnnonce();
            annonce.setDisponible(false);
            annonceRepository.save(annonce);

            // Les autres candidatures encore actives sont refusées
            repository.findByAnnonceId(annonce.getId()).stream()
                    .filter(o -> !o.getId().equals(saved.getId()))
                    .filter(o -> o.getStatut() == StatutCandidature.EN_ATTENTE
                            || o.getStatut() == StatutCandidature.EN_EXAMEN)
                    .forEach(o -> o.setStatut(StatutCandidature.REFUSEE));

            // Publication asynchrone (RabbitMQ) de l'événement AdoptionCompleted
            try {
                eventPublisher.publishAdoptionCompleted(new AdoptionCompletedEvent(
                        annonce.getId(),
                        saved.getId(),
                        annonce.getIdAnimal(),
                        annonce.getIdRefuge(),
                        saved.getIdCandidat(),
                        LocalDate.now()
                ));
            } catch (Exception e) {
                log.error("Échec de publication de AdoptionCompleted : {}", e.getMessage());
            }

            // 🔥 FLUX B : appel synchrone à Donation pour réserver des ressources
            DonationRequestResponseDto donation = donationResolver
                    .reserverRessourcesPourAdoption(annonce.getId(), annonce.getIdAnimal(), annonce.getIdRefuge());
            if (donation != null) {
                log.info("Flux B : ressources réservées pour annonce {} (donation id={})",
                        annonce.getId(), donation.id());
            }
        }
        return saved;
    }

    /**
     * Avant d'approuver une adoption issue de lost-and-found :
     * - le rapport doit exister, être ouvert et sans réclamation active (sinon 409),
     * - puis il est clôturé côté lost-and-found.
     * Si lost-and-found est indisponible, on refuse l'approbation (503) pour rester cohérent.
     */
    private void synchroniserRapport(AnnonceAdoption annonce) {
        if (!rapportResolver.estLostAndFound(annonce)) {
            return;
        }
        ReportDto rapport = rapportResolver.trouver(annonce);
        if (rapport == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Rapport lost-and-found introuvable ou service indisponible : approbation impossible");
        }
        if (estTermine(rapport.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le rapport lost-and-found est déjà " + rapport.status());
        }
        List<ClaimDto> claims = lostAndFoundClient.getClaims(rapport.id());
        if (claims != null && aReclamationActive(claims)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Une réclamation de propriétaire est en cours : adoption impossible");
        }
        lostAndFoundClient.updateReportStatus(rapport.id(), Map.of("status", "CLOSED"));
        log.info("Rapport lost-and-found {} clôturé suite à l'adoption (annonce {})", rapport.id(), annonce.getId());
    }

    public void delete(Long id) {
        repository.delete(findById(id));
    }
}