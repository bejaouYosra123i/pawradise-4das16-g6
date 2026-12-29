package com.pawradise.lostandfoundservice.feignClient;

import com.pawradise.lostandfoundservice.dto.AnnonceAdoptionDto;
import com.pawradise.lostandfoundservice.dto.CandidatureDto;
import com.pawradise.lostandfoundservice.dto.CreateAnnonceRequest;
import com.pawradise.lostandfoundservice.exception.ServiceUnavailableException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AdoptionClientFallbackFactory implements FallbackFactory<AdoptionClient> {

    @Override
    public AdoptionClient create(Throwable cause) {
        return new AdoptionClient() {
            @Override
            public AnnonceAdoptionDto createAnnonce(CreateAnnonceRequest request) {
                throw new ServiceUnavailableException("Adoption service unavailable", cause);
            }

            @Override
            public List<AnnonceAdoptionDto> getAllAnnonces() {
                throw new ServiceUnavailableException("Adoption service unavailable", cause);
            }

            @Override
            public AnnonceAdoptionDto getAnnonce(Long id) {
                throw new ServiceUnavailableException("Adoption service unavailable", cause);
            }

            @Override
            public AnnonceAdoptionDto cloturerAnnonce(Long id) {
                throw new ServiceUnavailableException("Adoption service unavailable", cause);
            }

            @Override
            public List<CandidatureDto> getCandidatures(Long annonceId) {
                throw new ServiceUnavailableException("Adoption service unavailable", cause);
            }
        };
    }
}
