package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.adoption.dto.AnnonceDetailsDto;
import tn.esprit.adoption.dto.ReportDto;
import tn.esprit.adoption.entity.AnnonceAdoption;
import tn.esprit.adoption.exception.ResourceNotFoundException;
import tn.esprit.adoption.repository.AnnonceAdoptionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AnnonceAdoptionService {

    private final AnnonceAdoptionRepository repository;
    private final RapportResolver rapportResolver;
    private final VaccinationResolver vaccinationResolver;

    @Transactional(readOnly = true)
    public List<AnnonceAdoption> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public List<AnnonceAdoption> findDisponibles() {
        return repository.findByDisponibleTrue();
    }

    @Transactional(readOnly = true)
    public AnnonceAdoption findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public AnnonceDetailsDto getDetails(Long id) {
        AnnonceAdoption a = findById(id);
        ReportDto rapport = rapportResolver.trouver(a);
        String origine = rapport != null ? "LOST_AND_FOUND"
                : (a.getIdAnimal() != null && a.getIdAnimal().startsWith("LF-")
                   ? "LOST_AND_FOUND (indisponible)" : "REFUGE");
        return new AnnonceDetailsDto(a.getId(), a.getIdAnimal(), a.getIdRefuge(),
                a.getDescription(), a.getDateAnnonce(), a.isDisponible(),
                a.getCandidatures().size(), rapport, origine);
    }

    public AnnonceAdoption create(AnnonceAdoption annonce) {
        annonce.setId(null);
        if (annonce.getDateAnnonce() == null) {
            annonce.setDateAnnonce(LocalDate.now());
        }

        // Vérification synchrone : l'animal est-il vacciné ?
        Boolean vaccine = vaccinationResolver.estVaccineAJour(annonce.getIdAnimal());
        if (Boolean.FALSE.equals(vaccine)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "L'animal " + annonce.getIdAnimal()
                            + " n'est pas à jour de ses vaccinations : annonce refusée");
        }
        // Si vaccine == null → vetcare indisponible → on accepte (dégradation douce)
        // Si vaccine == true → OK

        return repository.save(annonce);
    }

    public AnnonceAdoption update(Long id, AnnonceAdoption data) {
        AnnonceAdoption existing = findById(id);
        existing.setIdAnimal(data.getIdAnimal());
        existing.setIdRefuge(data.getIdRefuge());
        existing.setDescription(data.getDescription());
        existing.setDisponible(data.isDisponible());
        return repository.save(existing);
    }

    public void delete(Long id) {
        repository.delete(findById(id));
    }

    public AnnonceAdoption publier(Long id) {
        AnnonceAdoption annonce = findById(id);
        annonce.setDisponible(true);
        return repository.save(annonce);
    }

    public AnnonceAdoption cloturer(Long id) {
        AnnonceAdoption annonce = findById(id);
        annonce.setDisponible(false);
        return repository.save(annonce);
    }
}