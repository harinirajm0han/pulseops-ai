package com.pulseops.backend.exception;

public class MonitoredServiceNotFoundException extends RuntimeException {

    public MonitoredServiceNotFoundException(Long id) {
        super("Monitored service not found with ID: " + id);
    }
}
