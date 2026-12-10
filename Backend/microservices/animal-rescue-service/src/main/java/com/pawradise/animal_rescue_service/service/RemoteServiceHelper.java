package com.pawradise.animal_rescue_service.service;

import com.pawradise.animal_rescue_service.exception.BusinessConflictException;
import com.pawradise.animal_rescue_service.exception.RemoteServiceException;
import com.pawradise.animal_rescue_service.exception.ResourceNotFoundException;
import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import org.springframework.http.HttpStatus;

import java.util.function.Supplier;

final class RemoteServiceHelper {

    private RemoteServiceHelper() {
    }

    static <T> T execute(String serviceName, String notFoundMessage, Supplier<T> remoteCall) {
        try {
            return remoteCall.get();
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException(notFoundMessage);
        } catch (FeignException.Conflict ex) {
            throw new BusinessConflictException("Conflit signalé par " + serviceName + " : " + ex.getMessage());
        } catch (FeignException.BadRequest ex) {
            throw new IllegalArgumentException("Requête invalide refusée par " + serviceName + " : " + ex.getMessage());
        } catch (RetryableException | FeignException.ServiceUnavailable ex) {
            throw new RemoteServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service " + serviceName + " est indisponible");
        } catch (DecodeException | FeignException.FeignServerException ex) {
            throw new RemoteServiceException(
                    HttpStatus.BAD_GATEWAY,
                    "Réponse invalide ou erreur interne du service " + serviceName);
        } catch (FeignException ex) {
            HttpStatus status = (ex.status() <= 0 || ex.status() == 503)
                    ? HttpStatus.SERVICE_UNAVAILABLE
                    : HttpStatus.BAD_GATEWAY;
            throw new RemoteServiceException(
                    status,
                    "Erreur lors de l'appel à " + serviceName + " (HTTP " + ex.status() + ")");
        }
    }
}
