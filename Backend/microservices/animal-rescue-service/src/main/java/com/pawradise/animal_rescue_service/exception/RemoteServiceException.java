package com.pawradise.animal_rescue_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class RemoteServiceException extends RuntimeException {

    private final HttpStatus status;

    public RemoteServiceException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public RemoteServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }
}
