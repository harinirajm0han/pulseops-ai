
package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalyticsResponse;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.exception.IncidentNotFoundException;
import com.pulseops.backend.repository.IncidentRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;

    public IncidentService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    // Create a new incident
    public Incident createIncident(Incident incident) {
        incident.setStatus("OPEN");
        return incidentRepository.save(incident);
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

        existingIncident.setTitle(updatedIncident.getTitle());
        existingIncident.setDescription(updatedIncident.getDescription());
        existingIncident.setSeverity(updatedIncident.getSeverity());
        existingIncident.setAffectedService(updatedIncident.getAffectedService());

        if (updatedIncident.getStatus() != null) {
            existingIncident.setStatus(updatedIncident.getStatus());
        }

        return incidentRepository.save(existingIncident);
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
