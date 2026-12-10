package com.pawradise.vetcare.client;

import com.pawradise.vetcare.exceptions.ResourceNotFoundException;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Translates a remote failure into a meaningful VetCare exception. */
public final class RemoteErrors {

    private RemoteErrors() {}

    public static RuntimeException translate(String service, String what, Throwable cause) {
        if (cause instanceof FeignException.NotFound) {
            return new ResourceNotFoundException(what + " not found in " + service);
        }
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                service + " service is unavailable");
    }
}
