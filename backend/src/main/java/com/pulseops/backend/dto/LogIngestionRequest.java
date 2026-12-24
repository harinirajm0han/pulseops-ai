package com.pulseops.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record LogIngestionRequest(
        @NotBlank
        @Size(max = 100)
        String serviceName,

        @NotBlank
        @Pattern(
                regexp = "(?i)ERROR|WARN|WARNING|INFO|DEBUG|TRACE",
                message = "Level must be ERROR, WARN, INFO, DEBUG or TRACE"
        )
        String level,

        @NotBlank
        @Size(max = 4000)
        String message,

        LocalDateTime timestamp
) {
}
