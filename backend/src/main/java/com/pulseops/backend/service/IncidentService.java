
package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalyticsResponse;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.event.IncidentNotificationEvent;
import com.pulseops.backend.exception.IncidentNotFoundException;
import com.pulseops.backend.repository.IncidentRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final ApplicationEventPublisher eventPublisher;

    public IncidentService(
            IncidentRepository incidentRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.incidentRepository = incidentRepository;
        this.eventPublisher = eventPublisher;
    }

    // Create a new incident
    public Incident createIncident(Incident incident) {
        incident.setStatus("OPEN");
        Incident savedIncident = incidentRepository.save(incident);
        eventPublisher.publishEvent(IncidentNotificationEvent.created(savedIncident));
        return savedIncident;
    }

    // Retrieve all incidents
    public List<Incident> getAllIncidents() {
        return incidentRepository.findAll();
    }

    // Retrieve incident by ID
    public Incident getIncidentById(Long id) {
        return incidentRepository.findById(id)
                .orElseThrow(() ->
                    new IncidentNotFoundException("Incident not found with ID: " + id));
    }

    // Update an incident
    public Incident updateIncident(Long id, Incident updatedIncident) {

        Incident existingIncident = getIncidentById(id);
        String previousSeverity = existingIncident.getSeverity();
        String previousStatus = existingIncident.getStatus();

        existingIncident.setTitle(updatedIncident.getTitle());
        existingIncident.setDescription(updatedIncident.getDescription());
        existingIncident.setSeverity(updatedIncident.getSeverity());
        existingIncident.setAffectedService(updatedIncident.getAffectedService());

        if (updatedIncident.getStatus() != null) {
            existingIncident.setStatus(updatedIncident.getStatus());
        }

        Incident savedIncident = incidentRepository.save(existingIncident);
        boolean severityChanged = !Objects.equals(
                previousSeverity,
                savedIncident.getSeverity()
        );
        boolean statusChanged = !Objects.equals(
                previousStatus,
                savedIncident.getStatus()
        );

        if (severityChanged || statusChanged) {
            eventPublisher.publishEvent(
                    IncidentNotificationEvent.updated(
                            savedIncident,
                            previousSeverity,
                            previousStatus
                    )
            );
        }

        return savedIncident;
    }

    // Delete an incident
    public void deleteIncident(Long id) {
        Incident incident = getIncidentById(id);
        incidentRepository.delete(incident);
    }

    // Generate incident analytics
    public IncidentAnalyticsResponse getIncidentAnalytics() {
        long totalIncidents = incidentRepository.count();
        long openIncidents = incidentRepository.countByStatus("OPEN");
        long resolvedIncidents = incidentRepository.countByStatus("RESOLVED");
        long criticalIncidents = incidentRepository.countBySeverity("CRITICAL");
        long highSeverityIncidents = incidentRepository.countBySeverity("HIGH");

        Map<String, Long> incidentsBySeverity = new LinkedHashMap<>();
        for (Object[] result : incidentRepository.countIncidentsBySeverity()) {
            incidentsBySeverity.put((String) result[0], (Long) result[1]);
        }

        Map<String, Long> incidentsByStatus = new LinkedHashMap<>();
        for (Object[] result : incidentRepository.countIncidentsByStatus()) {
            incidentsByStatus.put((String) result[0], (Long) result[1]);
        }

        return new IncidentAnalyticsResponse(
                totalIncidents,
                openIncidents,
                resolvedIncidents,
                criticalIncidents,
                highSeverityIncidents,
                incidentsBySeverity,
                incidentsByStatus
        );
    }
}
