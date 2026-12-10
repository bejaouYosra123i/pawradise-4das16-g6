package tn.esprit.marketplace.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.esprit.marketplace.exception.ExternalServiceException;
import tn.esprit.marketplace.exception.ResourceNotFoundException;

@Slf4j
@Component
public class AnimalRescueClient {

    private final RestClient restClient;

    public AnimalRescueClient(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://animal-rescue-service").build();
    }

    public record RescueMissionDto(Long id, String missionCode, String status,
                                   String animalCondition, Long requestId, Long teamId) {
    }

    public record RescueRequestDto(Long id, Long animalId, String animalType,
                                   String locationAddress, String urgencyLevel, String status) {
    }

    public RescueMissionDto getMission(Long missionId) {
        try {
            RescueMissionDto dto = restClient.get()
                    .uri("/api/rescue/missions/{id}", missionId)
                    .retrieve()
                    .body(RescueMissionDto.class);
            if (dto == null) {
                throw new ResourceNotFoundException("Mission de sauvetage", missionId);
            }
            return dto;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Mission de sauvetage", missionId);
        } catch (RestClientException e) {
            log.error("Erreur lors de l'appel a animal-rescue-service pour la mission {}", missionId, e);
            throw new ExternalServiceException("Service Animal Rescue temporairement indisponible");
        }
    }

    public RescueRequestDto getRequest(Long requestId) {
        try {
            RescueRequestDto dto = restClient.get()
                    .uri("/api/rescue/requests/{id}", requestId)
                    .retrieve()
                    .body(RescueRequestDto.class);
            if (dto == null) {
                throw new ResourceNotFoundException("Demande de sauvetage", requestId);
            }
            return dto;
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Demande de sauvetage", requestId);
        } catch (RestClientException e) {
            log.error("Erreur lors de l'appel a animal-rescue-service pour la demande {}", requestId, e);
            throw new ExternalServiceException("Service Animal Rescue temporairement indisponible");
        }
    }
}
