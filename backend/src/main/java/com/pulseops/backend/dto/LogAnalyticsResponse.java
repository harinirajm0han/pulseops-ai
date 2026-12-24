package com.pulseops.backend.dto;

public record LogAnalyticsResponse(
        long totalLogs24h,
        long errorCount24h,
        long warningCount24h,
        long uniquePatterns24h,
        long anomalyCount
) {
}
