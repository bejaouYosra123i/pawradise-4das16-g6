package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.client.LostAndFoundClient;
import tn.esprit.adoption.dto.ReportDto;
import tn.esprit.adoption.entity.AnnonceAdoption;

@Component
@RequiredArgsConstructor
public class RapportResolver {

    private final LostAndFoundClient client;

    /** Retrouve le rapport lost-and-found lié à l'annonce, ou null. */
    public ReportDto trouver(AnnonceAdoption annonce) {
        String idAnimal = annonce.getIdAnimal();
        if (idAnimal != null && idAnimal.startsWith("LF-")) {
            try {
                return client.getFoundReport(Long.parseLong(idAnimal.substring(3)));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return client.getAllReports().stream()
                .filter(r -> annonce.getId().equals(r.adoptionListingId()))
                .findFirst()
                .orElse(null);
    }
}
