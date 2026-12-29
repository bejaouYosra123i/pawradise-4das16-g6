package tn.esprit.adoption.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.dto.DonationRequestCreateDto;
import tn.esprit.adoption.dto.DonationRequestResponseDto;

@Slf4j
@Component
public class DonationClientFallbackFactory implements FallbackFactory<DonationClient> {

    @Override
    public DonationClient create(Throwable cause) {
        log.warn("donation-service indisponible : {}", cause.getMessage());
        return request -> {
            // Dégradation douce : on retourne null → l'adoption n'est pas bloquée
            return null;
        };
    }
}