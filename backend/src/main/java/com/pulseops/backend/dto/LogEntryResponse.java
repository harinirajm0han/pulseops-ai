package com.pulseops.backend.dto;

import java.time.LocalDateTime;

public record LogEntryResponse(
        Long id,
        String serviceName,
        String level,
        String message,
        LocalDateTime occurredAt,
        String fingerprint
) {
}
