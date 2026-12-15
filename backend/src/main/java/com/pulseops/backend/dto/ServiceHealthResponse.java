package com.pulseops.backend.dto;

import java.time.LocalDateTime;

public record ServiceHealthResponse(
    Long id,
    String name,
    String url,
    Long thresholdMs,
    String status,
    Integer responseTimeMs,
    Integer httpStatus,
    String message,
    LocalDateTime lastCheckedAt
) {
}
