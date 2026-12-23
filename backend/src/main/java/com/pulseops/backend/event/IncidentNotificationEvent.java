package com.pulseops.backend.event;

import com.pulseops.backend.entity.Incident;

import java.time.LocalDateTime;

public record IncidentNotificationEvent(
        Long incidentId,
        String eventType,
        String title,
        String description,
        String affectedService,
        String severity,
        String status,
        String previousSeverity,
        String previousStatus,
        LocalDateTime createdAt
) {

    public static IncidentNotificationEvent created(Incident incident) {
        return new IncidentNotificationEvent(
                incident.getId(),
                "CREATED",
                incident.getTitle(),
                incident.getDescription(),
                incident.getAffectedService(),
                incident.getSeverity(),
                incident.getStatus(),
                null,
                null,
                incident.getCreatedAt()
        );
    }

    public static IncidentNotificationEvent updated(
            Incident incident,
            String previousSeverity,
            String previousStatus
    ) {
        return new IncidentNotificationEvent(
                incident.getId(),
                "UPDATED",
                incident.getTitle(),
                incident.getDescription(),
                incident.getAffectedService(),
                incident.getSeverity(),
                incident.getStatus(),
                previousSeverity,
                previousStatus,
                incident.getCreatedAt()
        );
    }
}
