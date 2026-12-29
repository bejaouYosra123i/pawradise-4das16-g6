package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.client.VetCareClient;
import tn.esprit.adoption.dto.VaccinationStatusDto;

@Slf4j
@Component
@RequiredArgsConstructor
public class VaccinationResolver {

    private final VetCareClient vetCareClient;

    /**
     * Vérifie si l'animal est à jour de ses vaccins.
     * @return TRUE = vacciné et à jour, FALSE = vaccins en retard, NULL = impossible de vérifier
     */
    public Boolean estVaccineAJour(String idAnimal) {
        Long animalId = parseAnimalId(idAnimal);
        if (animalId == null) {
            log.warn("idAnimal '{}' non numérique : vérification vaccination ignorée", idAnimal);
            return null;
        }
        try {
            VaccinationStatusDto status = vetCareClient.getVaccinationStatus(animalId);
            if (status == null) {
                log.warn("vetcare indisponible pour l'animal {} : vérification ignorée", animalId);
                return null;
            }
            return status.upToDate();
        } catch (Exception e) {
            log.warn("Erreur vetcare pour l'animal {} : {}", animalId, e.getMessage());
            return null;
        }
    }

    private Long parseAnimalId(String idAnimal) {
        if (idAnimal == null) return null;
        try {
            return Long.parseLong(idAnimal.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}