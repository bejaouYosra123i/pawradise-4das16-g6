package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.client.LostAndFoundClient;
import tn.esprit.adoption.dto.ReportDto;
import tn.esprit.adoption.entity.AnnonceAdoption;

@Component
@RequiredArgsConstructor
public class RapportResolver {

    private static final String REFUGE_LOST_FOUND = "LOST-FOUND";

    private final LostAndFoundClient client;

    /** Une annonce vient de lost-and-found si son refuge est LOST-FOUND ou si son idAnimal vaut LF-xx. */
    public boolean estLostAndFound(AnnonceAdoption annonce) {
        return REFUGE_LOST_FOUND.equals(annonce.getIdRefuge())
                || (annonce.getIdAnimal() != null && annonce.getIdAnimal().startsWith("LF-"));
    }

    /** Retrouve le rapport lost-and-found lié à l'annonce, ou null (introuvable ou service indisponible). */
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