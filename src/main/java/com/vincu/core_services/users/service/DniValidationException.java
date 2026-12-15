package com.vincu.core_services.users.service;

import org.springframework.http.HttpStatus;

public class DniValidationException extends RuntimeException {

    private final HttpStatus status;

    public DniValidationException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
