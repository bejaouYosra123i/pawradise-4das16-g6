package com.pawradise.animal_rescue_service.client;

import com.pawradise.animal_rescue_service.exception.RemoteServiceException;
import feign.FeignException;
import org.springframework.http.HttpStatus;

final class RemoteServiceFallbacks {

    private RemoteServiceFallbacks() {
    }

    static RuntimeException asException(String serviceName, Throwable cause) {
        if (cause instanceof FeignException feignException) {
            return feignException;
        }

        return new RemoteServiceException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Le service " + serviceName + " est temporairement indisponible",
                cause
        );
    }
}
