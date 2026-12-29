package com.pawradise.vetcare.client;

import com.pawradise.vetcare.dto.AnnonceDto;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class AdoptionClientFallbackFactory implements FallbackFactory<AdoptionClient> {

    @Override
    public AdoptionClient create(Throwable cause) {
        return id -> {
            throw RemoteErrors.translate("Adoption", "Adoption listing " + id, cause);
        };
    }
}
