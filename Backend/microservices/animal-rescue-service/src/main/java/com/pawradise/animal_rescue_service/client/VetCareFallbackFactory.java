package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.client.dto.VetMedicalRecordDTO;
import com.pawradise.animal_rescue_service.client.dto.VetVaccinationStatusDTO;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class VetCareFallbackFactory implements FallbackFactory<VetCareClient> {

    @Override
    public VetCareClient create(Throwable cause) {
        return new VetCareClient() {
            @Override
            public VetMedicalRecordDTO getMedicalRecord(Long animalId) {
                throw RemoteServiceFallbacks.asException("VetCare", cause);
            }

            @Override
            public VetVaccinationStatusDTO getVaccinationStatus(Long animalId) {
                throw RemoteServiceFallbacks.asException("VetCare", cause);
            }
        };
    }
}
