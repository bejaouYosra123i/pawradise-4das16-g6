package com.pawradise.lostandfoundservice.feignClient;

import com.pawradise.lostandfoundservice.dto.MedicalRecordDto;
import com.pawradise.lostandfoundservice.dto.VaccinationStatusDto;
import com.pawradise.lostandfoundservice.exception.ServiceUnavailableException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class VetCareClientFallbackFactory implements FallbackFactory<VetCareClient> {

    @Override
    public VetCareClient create(Throwable cause) {
        return new VetCareClient() {
            @Override
            public MedicalRecordDto getMedicalRecord(Long animalId) {
                throw new ServiceUnavailableException("VetCare service unavailable", cause);
            }

            @Override
            public VaccinationStatusDto getVaccinationStatus(Long animalId) {
                throw new ServiceUnavailableException("VetCare service unavailable", cause);
            }
        };
    }
}
