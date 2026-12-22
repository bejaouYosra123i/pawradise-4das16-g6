package tn.esprit.adoption.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.adoption.dto.VaccinationStatusDto;

@Slf4j
@Component
public class VetCareClientFallbackFactory implements FallbackFactory<VetCareClient> {

    @Override
    public VetCareClient create(Throwable cause) {
        log.warn("vetcare-service indisponible : {}", cause.getMessage());
        return animalId -> null;
    }
}