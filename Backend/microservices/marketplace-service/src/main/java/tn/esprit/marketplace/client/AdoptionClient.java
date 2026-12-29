package tn.esprit.marketplace.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.esprit.marketplace.exception.ExternalServiceException;
import tn.esprit.marketplace.exception.ResourceNotFoundException;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
public class AdoptionClient {

    private final RestClient restClient;

    public AdoptionClient(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://adoption-service").build();
    }

    public record CandidatureDto(Long id, String idCandidat, String statut, String message) {
    }

    public record AnnonceDto(Long id, String idAnimal, String idRefuge, String description, boolean disponible) {
    }

    public Optional<AnnonceDto> findAnnonceByAnimalId(String animalId) {
        try {
            List<AnnonceDto> annonces = restClient.get()
                    .uri("/api/annonces")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<AnnonceDto>>() {});
            if (annonces == null) {
                return Optional.empty();
            }
            return annonces.stream()
                    .filter(a -> animalId.equals(a.idAnimal()) || String.valueOf(a.id()).equals(animalId))
                    .findFirst();
        } catch (RestClientException e) {
            log.error("Erreur lors de l'appel a adoption-service pour l'animal {}", animalId, e);
            throw new ExternalServiceException("Service Adoption temporairement indisponible");
        }
    }

    public CandidatureDto getCandidature(Long candidatureId) {
        try {
            CandidatureDto dto = restClient.get()
                    .uri("/api/candidatures/{id}", candidatureId)
                    .retrieve()
                    .body(CandidatureDto.class);
            if (dto == null) {
                throw new ResourceNotFoundException("Candidature", candidatureId);
            }
            return dto;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Candidature", candidatureId);
        } catch (RestClientException e) {
            log.error("Erreur lors de l'appel a adoption-service pour la candidature {}", candidatureId, e);
            throw new ExternalServiceException("Service Adoption temporairement indisponible");
        }
    }
}
