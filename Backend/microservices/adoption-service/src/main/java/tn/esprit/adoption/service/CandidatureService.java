package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.adoption.client.LostAndFoundClient;
import tn.esprit.adoption.dto.ClaimDto;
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

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public Candidature create(Long annonceId, Candidature data) {
        AnnonceAdoption annonce = annonceRepository.findById(annonceId)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce introuvable : " + annonceId));
        if (!annonce.isDisponible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Annonce non disponible");
        }

        verifierDisponibiliteLostAndFound(annonce);

        data.setId(null);
        data.setAnnonce(annonce);
        data.setDateDepot(LocalDate.now());
        data.setStatut(StatutCandidature.EN_ATTENTE);
        return repository.save(data);
    }

    private void verifierDisponibiliteLostAndFound(AnnonceAdoption annonce) {
        ReportDto rapport = rapportResolver.trouver(annonce);
        if (rapport == null) {
            return;
        }

        String statutRapport = rapport.status();
        if ("CLOSED".equalsIgnoreCase(statutRapport) || "RECOVERED".equalsIgnoreCase(statutRapport)) {
            annonce.setDisponible(false);
            annonceRepository.save(annonce);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Annonce clôturée : le rapport lost-and-found est déjà " + statutRapport);
        }

        if (rapport.id() != null) {
            List<ClaimDto> claims = lostAndFoundClient.getClaims(rapport.id());
            boolean reclamationActive = claims != null && claims.stream()
                    .anyMatch(c -> "PENDING".equalsIgnoreCase(c.status())
                            || "ACCEPTED".equalsIgnoreCase(c.status()));
            if (reclamationActive) {
                annonce.setDisponible(false);
                annonceRepository.save(annonce);
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Annonce clôturée : une réclamation de propriétaire est en cours ou acceptée");
            }
        }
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

    @Transactional(noRollbackFor = ResponseStatusException.class)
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
            synchroniserApprobationAvecLostAndFound(c.getAnnonce());
        }

        c.setStatut(nouveau);
        Candidature saved = repository.save(c);

        if (nouveau == StatutCandidature.APPROUVEE) {
            AnnonceAdoption annonce = saved.getAnnonce();
            annonce.setDisponible(false);
            annonceRepository.save(annonce);

            repository.findByAnnonceId(annonce.getId()).stream()
                    .filter(autre -> !autre.getId().equals(saved.getId()))
                    .filter(autre -> autre.getStatut() == StatutCandidature.EN_ATTENTE
                            || autre.getStatut() == StatutCandidature.EN_EXAMEN)
                    .forEach(autre -> {
                        autre.setStatut(StatutCandidature.REFUSEE);
                        repository.save(autre);
                    });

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
        }
        return saved;
    }

    private void synchroniserApprobationAvecLostAndFound(AnnonceAdoption annonce) {
        ReportDto rapport = rapportResolver.trouver(annonce);
        if (rapport == null || rapport.id() == null) {
            return;
        }

        if ("RECOVERED".equalsIgnoreCase(rapport.status())) {
            annonce.setDisponible(false);
            annonceRepository.save(annonce);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Approbation impossible : le rapport lost-and-found est déjà RECOVERED");
        }

        List<ClaimDto> claims = lostAndFoundClient.getClaims(rapport.id());
        boolean reclamationActive = claims != null && claims.stream()
                .anyMatch(c -> "PENDING".equalsIgnoreCase(c.status())
                        || "ACCEPTED".equalsIgnoreCase(c.status()));
        if (reclamationActive) {
            annonce.setDisponible(false);
            annonceRepository.save(annonce);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Approbation impossible : une réclamation propriétaire est en cours ou acceptée");
        }

        if (!"CLOSED".equalsIgnoreCase(rapport.status())) {
            ReportDto rapportCloture = rapport.withStatus("CLOSED");
            lostAndFoundClient.updateFoundReport(rapport.id(), rapportCloture);
        }
    }

    public void delete(Long id) {
        repository.delete(findById(id));
    }
}