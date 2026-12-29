package tn.esprit.adoption.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.client.DonationClient;
import tn.esprit.adoption.dto.DonationRequestCreateDto;
import tn.esprit.adoption.dto.DonationRequestResponseDto;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DonationResolver {

    private final DonationClient donationClient;

    /**
     * Réserve des ressources auprès de donation-service quand une adoption est approuvée.
     * @return la réponse de donation-service, ou null si indisponible (dégradation douce)
     */
    public DonationRequestResponseDto reserverRessourcesPourAdoption(
            Long annonceId, String idAnimal, String idRefuge) {
        try {
            DonationRequestCreateDto request = new DonationRequestCreateDto(
                    "SHELTER",
                    idRefuge != null ? idRefuge : String.valueOf(annonceId),
                    null, // pas de mission de sauvetage
                    List.of(new DonationRequestCreateDto.Item("000000000000000000000002", 1)),
                    "NORMAL",
                    "Réservation automatique suite à adoption #" + annonceId + " (animal " + idAnimal + ")"
            );
            DonationRequestResponseDto resp = donationClient.createResourceRequest(request);
            if (resp != null) {
                log.info("Flux B OK : ressources réservées (id={}) pour adoption {} / animal {}",
                        resp.id(), annonceId, idAnimal);
            } else {
                log.warn("Flux B : donation-service indisponible pour adoption {}", annonceId);
            }
            return resp;
        } catch (Exception e) {
            log.warn("Flux B : échec réservation ressources pour adoption {} : {}",
                    annonceId, e.getMessage());
            return null;
        }
    }
}