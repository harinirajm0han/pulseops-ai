package com.pulseops.backend.dto;

import java.time.LocalDateTime;

public record LogAnomalyResponse(
        String serviceName,
        String type,
        long currentErrorCount,
        double baselineAverage,
        double spikeRatio,
        LocalDateTime detectedAt,
        String description
) {
}
