package com.pulseops.backend.dto;

import java.util.Map;

public class IncidentAnalyticsResponse {

    private long totalIncidents;
    private long openIncidents;
    private long resolvedIncidents;
    private long criticalIncidents;
    private long highSeverityIncidents;

    private Map<String, Long> incidentsBySeverity;
    private Map<String, Long> incidentsByStatus;

    public IncidentAnalyticsResponse(
            long totalIncidents,
            long openIncidents,
            long resolvedIncidents,
            long criticalIncidents,
            long highSeverityIncidents,
            Map<String, Long> incidentsBySeverity,
            Map<String, Long> incidentsByStatus) {

        this.totalIncidents = totalIncidents;
        this.openIncidents = openIncidents;
        this.resolvedIncidents = resolvedIncidents;
        this.criticalIncidents = criticalIncidents;
        this.highSeverityIncidents = highSeverityIncidents;
        this.incidentsBySeverity = incidentsBySeverity;
        this.incidentsByStatus = incidentsByStatus;
    }

    public long getTotalIncidents() {
        return totalIncidents;
    }

    public long getOpenIncidents() {
        return openIncidents;
    }

    public long getResolvedIncidents() {
        return resolvedIncidents;
    }

    public long getCriticalIncidents() {
        return criticalIncidents;
    }

    public long getHighSeverityIncidents() {
        return highSeverityIncidents;
    }

    public Map<String, Long> getIncidentsBySeverity() {
        return incidentsBySeverity;
    }

    public Map<String, Long> getIncidentsByStatus() {
        return incidentsByStatus;
    }
}