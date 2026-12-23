package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.HealthCheck;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.entity.MonitoredService;
import com.pulseops.backend.repository.HealthCheckRepository;
import com.pulseops.backend.repository.MonitoredServiceRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class DeterministicIncidentAnalysisService {

    private final MonitoredServiceRepository monitoredServiceRepository;
    private final HealthCheckRepository healthCheckRepository;

    public DeterministicIncidentAnalysisService(
            MonitoredServiceRepository monitoredServiceRepository,
            HealthCheckRepository healthCheckRepository) {
        this.monitoredServiceRepository = monitoredServiceRepository;
        this.healthCheckRepository = healthCheckRepository;
    }

    public IncidentAnalysisResponse analyze(Incident incident) {
        List<String> evidence = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        Optional<MonitoredService> matchingService =
            findMatchingService(incident.getAffectedService());

        if (matchingService.isEmpty()) {
            evidence.add(
                "No monitored service exactly matches the incident's affected service: "
                    + incident.getAffectedService()
            );
            recommendations.add(
                "Register the affected service in the Services page to enable health-based analysis."
            );
            recommendations.add(
                "Review application logs, deployment history and dependency health manually."
            );

            return response(
                incident,
                "Insufficient monitoring data",
                "LOW",
                "The incident could not be correlated with a registered monitored service. "
                    + "There is not enough telemetry to identify a likely infrastructure cause.",
                "UNKNOWN",
                evidence,
                recommendations
            );
        }

        MonitoredService service = matchingService.get();
        List<HealthCheck> history =
            healthCheckRepository.findByMonitoredServiceIdOrderByCheckedAtDesc(
                service.getId(),
                PageRequest.of(0, 10)
            );

        if (history.isEmpty()) {
            evidence.add(
                "The affected service is registered, but no health-check history is available."
            );
            recommendations.add("Run a manual health check from the Services page.");
            recommendations.add(
                "Inspect application logs and recent deployment or configuration changes."
            );

            return response(
                incident,
                "Insufficient health-check history",
                "LOW",
                "The affected service is monitored, but no health-check records are available "
                    + "to correlate with this incident.",
                "UNKNOWN",
                evidence,
                recommendations
            );
        }

        HealthCheck latest = history.get(0);
        String latestStatus = normalize(latest.getStatus());
        long downCount = history.stream()
            .filter(check -> "DOWN".equals(normalize(check.getStatus())))
            .count();
        long degradedCount = history.stream()
            .filter(check -> "DEGRADED".equals(normalize(check.getStatus())))
            .count();

        evidence.add("Latest health-check status: " + latest.getStatus());

        if (latest.getCheckedAt() != null) {
            evidence.add("Latest health check recorded at: " + latest.getCheckedAt());

            if (incident.getCreatedAt() != null) {
                evidence.add("Incident created at: " + incident.getCreatedAt());
                evidence.add(latest.getCheckedAt().isBefore(incident.getCreatedAt())
                    ? "The latest available health check occurred before the incident was created."
                    : "The latest available health check occurred at or after incident creation.");
            }
        }

        if (latest.getResponseTimeMs() != null) {
            evidence.add("Latest measured response time: "
                + latest.getResponseTimeMs() + " ms");
        }

        if (latest.getHttpStatus() != null) {
            evidence.add("Latest HTTP status code: " + latest.getHttpStatus());
        }

        if (latest.getMessage() != null && !latest.getMessage().isBlank()) {
            evidence.add("Health-check message: " + latest.getMessage());
        }

        evidence.add("Recent health checks: " + history.size()
            + " examined; " + downCount + " DOWN and " + degradedCount + " DEGRADED.");

        String probableCause;
        String confidence;
        String summary;
        String serviceStatus = latest.getStatus();

        if ("DOWN".equals(latestStatus)) {
            probableCause = "Service unavailability or connectivity failure";
            confidence = downCount >= 2 ? "HIGH" : "MEDIUM";
            summary = downCount >= 2
                ? "Multiple recent health checks report that the affected service is DOWN. "
                    + "This is strong evidence of an availability or connectivity problem, "
                    + "although it does not independently establish the underlying cause."
                : "The latest health check reports that the affected service is DOWN. "
                    + "This may indicate an availability or connectivity problem. "
                    + "Additional evidence is needed to confirm the cause.";
            recommendations.add(
                "Inspect application and infrastructure logs around the health-check timestamps."
            );
            recommendations.add(
                "Verify service availability, network connectivity, DNS resolution and dependencies."
            );
            recommendations.add(
                "Review recent deployments, configuration changes and infrastructure events."
            );
        } else if ("DEGRADED".equals(latestStatus)) {
            probableCause = "Elevated response time or an unsuccessful health check";
            confidence = degradedCount >= 2 ? "HIGH" : "MEDIUM";
            summary = degradedCount >= 2
                ? "Repeated recent health checks report degraded service health. "
                    + "Investigate performance bottlenecks and unsuccessful responses."
                : "The latest health check reports degraded service health. "
                    + "The issue may be intermittent; inspect response times and HTTP status codes.";
            recommendations.add(
                "Inspect application latency, resource utilization and slow downstream dependencies."
            );
            recommendations.add(
                "Review HTTP error rates and application logs for the affected time period."
            );
            recommendations.add(
                "Compare response times before and after recent deployments or configuration changes."
            );
        } else if ("HEALTHY".equals(latestStatus)) {
            probableCause = "No active service-health failure detected";
            confidence = "LOW";
            summary = "The latest health check reports that the affected service is HEALTHY. "
                + "The incident may be application-level, intermittent, dependency-specific, "
                + "or already recovered. Current health telemetry does not confirm a root cause.";
            recommendations.add(
                "Inspect application logs, distributed traces and error rates for the incident period."
            );
            recommendations.add(
                "Check downstream dependencies and business-level health indicators."
            );
            recommendations.add(
                "Compare the incident timestamp with recent deployments and configuration changes."
            );
        } else {
            probableCause = "Unknown service-health condition";
            confidence = "LOW";
            summary = "The latest health-check status is not recognized by the RCA engine. "
                + "More telemetry is required to determine a probable cause.";
            recommendations.add(
                "Inspect the health-check result and verify the monitoring configuration."
            );
            recommendations.add("Review application logs and service dependencies.");
        }

        return response(
            incident,
            probableCause,
            confidence,
            summary,
            serviceStatus,
            evidence,
            recommendations
        );
    }

    private Optional<MonitoredService> findMatchingService(String affectedService) {
        if (affectedService == null || affectedService.isBlank()) {
            return Optional.empty();
        }

        String expected = normalize(affectedService);
        return monitoredServiceRepository.findAll()
            .stream()
            .filter(service -> normalize(service.getName()).equals(expected))
            .findFirst();
    }

    private IncidentAnalysisResponse response(
            Incident incident,
            String probableCause,
            String confidence,
            String summary,
            String serviceStatus,
            List<String> evidence,
            List<String> recommendations) {
        return new IncidentAnalysisResponse(
            incident.getId(),
            incident.getTitle(),
            incident.getAffectedService(),
            probableCause,
            confidence,
            summary,
            serviceStatus,
            evidence,
            recommendations,
            LocalDateTime.now()
        );
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}