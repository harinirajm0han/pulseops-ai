package com.pulseops.backend.dto;

import java.time.LocalDateTime;

public record HealthCheckResponse(
    Long id,
    Long serviceId,
    String serviceName,
    String status,
    Integer responseTimeMs,
    Integer httpStatus,
    String message,
    LocalDateTime checkedAt
) {
}
