package tn.esprit.marketplace.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.esprit.marketplace.exception.ExternalServiceException;
import tn.esprit.marketplace.exception.ResourceNotFoundException;

import java.math.BigDecimal;
import java.util.Map;

@Slf4j
@Component
public class DonationClient {

    private final RestClient restClient;

    public DonationClient(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://donation-service").build();
    }

    public record CampaignBudgetResponse(String campaignId, String status,
                                         BigDecimal currentAmount, BigDecimal spentAmount,
                                         BigDecimal remainingBudget) {
    }

    public CampaignBudgetResponse spendCampaignBudget(String campaignId, BigDecimal amount) {
        try {
            return restClient.post()
                    .uri("/api/donations/campaigns/{id}/spend", campaignId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amount))
                    .retrieve()
                    .body(CampaignBudgetResponse.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Campagne de dons introuvable : " + campaignId);
        } catch (HttpClientErrorException.Conflict e) {
            throw new IllegalStateException("Campagne refusee par Donation : " + e.getResponseBodyAsString());
        } catch (HttpClientErrorException.BadRequest e) {
            throw new IllegalArgumentException("Requete invalide vers Donation : " + e.getResponseBodyAsString());
        } catch (RestClientException e) {
            log.error("Erreur lors du debit de la campagne {} sur donation-service", campaignId, e);
            throw new ExternalServiceException("Service Donation temporairement indisponible");
        }
    }

    public void refundCampaignBudget(String campaignId, BigDecimal amount) {
        try {
            restClient.post()
                    .uri("/api/donations/campaigns/{id}/refund", campaignId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amount))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("Campagne de dons introuvable : " + campaignId);
        } catch (HttpClientErrorException.Conflict e) {
            throw new IllegalStateException("Remboursement campagne refuse : " + e.getResponseBodyAsString());
        } catch (RestClientException e) {
            log.error("Erreur lors du remboursement de la campagne {} sur donation-service", campaignId, e);
            throw new ExternalServiceException("Service Donation temporairement indisponible");
        }
    }
}
