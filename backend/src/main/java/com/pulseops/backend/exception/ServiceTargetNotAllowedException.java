package com.pulseops.backend.exception;

public class ServiceTargetNotAllowedException extends RuntimeException {

    public ServiceTargetNotAllowedException(String message) {
        super(message);
    }
}
