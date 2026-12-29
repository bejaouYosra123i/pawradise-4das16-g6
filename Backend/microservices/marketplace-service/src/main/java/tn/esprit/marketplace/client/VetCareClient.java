package tn.esprit.marketplace.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.esprit.marketplace.exception.ExternalServiceException;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
public class VetCareClient {

    private final RestClient restClient;

    public VetCareClient(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://vetcare-service").build();
    }

    public record MedicalRecordDto(Long id, Long animalId, String bloodType,
                                   String allergies, String chronicConditions) {
    }

    public record VaccinationStatusDto(Long animalId, boolean upToDate, List<String> overdueVaccines) {
    }

    public Optional<MedicalRecordDto> getMedicalRecord(Long animalId) {
        try {
            return Optional.ofNullable(restClient.get()
                    .uri("/api/vetcare/animals/{animalId}/medical-record", animalId)
                    .retrieve()
                    .body(MedicalRecordDto.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            log.error("Erreur lors de l'appel a vetcare-service (medical-record) pour animal {}", animalId, e);
            throw new ExternalServiceException("Service VetCare temporairement indisponible");
        }
    }

    public VaccinationStatusDto getVaccinationStatus(Long animalId) {
        try {
            VaccinationStatusDto dto = restClient.get()
                    .uri("/api/vetcare/animals/{animalId}/vaccination-status", animalId)
                    .retrieve()
                    .body(VaccinationStatusDto.class);
            return dto == null ? new VaccinationStatusDto(animalId, true, List.of()) : dto;
        } catch (HttpClientErrorException.NotFound e) {
            return new VaccinationStatusDto(animalId, true, List.of());
        } catch (RestClientException e) {
            log.error("Erreur lors de l'appel a vetcare-service (vaccination-status) pour animal {}", animalId, e);
            throw new ExternalServiceException("Service VetCare temporairement indisponible");
        }
    }
}
