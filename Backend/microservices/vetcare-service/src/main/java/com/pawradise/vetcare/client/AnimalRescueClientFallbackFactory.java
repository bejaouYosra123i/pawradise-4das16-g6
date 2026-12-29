package com.pawradise.vetcare.client;

import com.pawradise.vetcare.dto.RescueMissionDto;
import com.pawradise.vetcare.dto.RescueRequestDto;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class AnimalRescueClientFallbackFactory implements FallbackFactory<AnimalRescueClient> {

    @Override
    public AnimalRescueClient create(Throwable cause) {
        return new AnimalRescueClient() {
            @Override
            public RescueRequestDto getRequest(Long id) {
                throw RemoteErrors.translate("Animal Rescue", "Rescue request " + id, cause);
            }

            @Override
            public RescueMissionDto getMission(Long id) {
                throw RemoteErrors.translate("Animal Rescue", "Rescue mission " + id, cause);
            }
        };
    }
}
