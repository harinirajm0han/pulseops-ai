package com.pulseops.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateMonitoredServiceRequest(

    @NotBlank(message = "Service name is required")
    @Size(max = 100, message = "Service name cannot exceed 100 characters")
    String name,

    @NotBlank(message = "Service URL is required")
    @Size(max = 2048, message = "Service URL cannot exceed 2048 characters")
    String url,

    @Positive(message = "Threshold must be positive")
    @Max(value = 60000, message = "Threshold cannot exceed 60000 milliseconds")
    Long thresholdMs

) {
}
