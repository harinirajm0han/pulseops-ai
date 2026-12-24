package com.pulseops.backend.dto;

import java.time.LocalDateTime;

public record LogPatternResponse(
        String serviceName,
        String level,
        String fingerprint,
        String sampleMessage,
        long occurrences,
        LocalDateTime lastSeen
) {
}
