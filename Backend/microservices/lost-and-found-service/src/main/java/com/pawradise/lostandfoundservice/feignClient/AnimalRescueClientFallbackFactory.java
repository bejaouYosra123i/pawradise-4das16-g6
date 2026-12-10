package com.pawradise.lostandfoundservice.feignClient;

import com.pawradise.lostandfoundservice.dto.RescueMissionDto;
import com.pawradise.lostandfoundservice.dto.RescueRequestResponseDto;
import com.pawradise.lostandfoundservice.exception.ServiceUnavailableException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AnimalRescueClientFallbackFactory implements FallbackFactory<AnimalRescueClient> {

    @Override
    public AnimalRescueClient create(Throwable cause) {
        return new AnimalRescueClient() {
            @Override
            public List<RescueRequestResponseDto> getRequests(String status) {
                throw new ServiceUnavailableException("Animal Rescue service unavailable", cause);
            }

            @Override
            public List<RescueMissionDto> getMissions(String status) {
                throw new ServiceUnavailableException("Animal Rescue service unavailable", cause);
            }
        };
    }
}
