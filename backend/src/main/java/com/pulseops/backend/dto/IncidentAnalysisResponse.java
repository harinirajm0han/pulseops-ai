package com.pulseops.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record IncidentAnalysisResponse(
    Long incidentId,
    String incidentTitle,
    String affectedService,
    String probableCause,
    String confidence,
    String summary,
    String serviceStatus,
    List<String> evidence,
    List<String> recommendations,
    LocalDateTime analyzedAt
) {}