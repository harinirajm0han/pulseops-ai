
package com.pulseops.backend.controller;

import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.repository.IncidentRepository;

import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "pulseops.ai.enabled=false")
@AutoConfigureMockMvc
@WithMockUser(roles = "ENGINEER")
@Transactional
class IncidentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IncidentRepository incidentRepository;

    // 1. Create incident
    @Test
    void shouldCreateIncident() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Database connection failure");
        incident.setDescription("Database connections are timing out");
        incident.setSeverity("HIGH");
        incident.setAffectedService("Database Service");

        mockMvc.perform(post("/api/incidents")
                        .with(user("engineer").roles("ENGINEER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(incident)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Database connection failure"))
                .andExpect(jsonPath("$.severity").value("HIGH"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    // 2. Retrieve all incidents
    @Test
    void shouldReturnAllIncidents() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Payment API failure");
        incident.setDescription("Payment API is unavailable");
        incident.setSeverity("CRITICAL");
        incident.setAffectedService("Payment Service");

        incidentRepository.save(incident);

        mockMvc.perform(get("/api/incidents")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Payment API failure"))
                .andExpect(jsonPath("$[0].severity").value("CRITICAL"));
    }

    // 3. Retrieve incident by ID
    @Test
    void shouldReturnIncidentById() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Authentication failure");
        incident.setDescription("Users cannot log in");
        incident.setSeverity("HIGH");
        incident.setAffectedService("Authentication Service");

        Incident savedIncident = incidentRepository.save(incident);

        mockMvc.perform(get("/api/incidents/" + savedIncident.getId())
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedIncident.getId()))
                .andExpect(jsonPath("$.title").value("Authentication failure"))
                .andExpect(jsonPath("$.severity").value("HIGH"));
    }

    @Test
    void shouldReturnDeterministicAnalysisWhenAiIsDisabled() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Payment API failure");
        incident.setDescription("Payment API is unavailable");
        incident.setSeverity("CRITICAL");
        incident.setAffectedService("Payment Service");
        Incident savedIncident = incidentRepository.save(incident);

        mockMvc.perform(get("/api/incidents/" + savedIncident.getId() + "/analysis")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentId").value(savedIncident.getId()))
                .andExpect(jsonPath("$.serviceStatus").value("UNKNOWN"))
                .andExpect(jsonPath("$.evidence").isArray());
    }

    // 4. Update incident
    @Test
    void shouldUpdateIncident() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Old API issue");
        incident.setDescription("Initial API problem");
        incident.setSeverity("MEDIUM");
        incident.setAffectedService("Payment Service");

        Incident savedIncident = incidentRepository.save(incident);

        Incident updatedIncident = new Incident();
        updatedIncident.setTitle("Updated API issue");
        updatedIncident.setDescription("API latency increased significantly");
        updatedIncident.setSeverity("CRITICAL");
        updatedIncident.setAffectedService("Payment Service");
        updatedIncident.setStatus("IN_PROGRESS");

        mockMvc.perform(put("/api/incidents/" + savedIncident.getId())
                        .with(user("engineer").roles("ENGINEER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatedIncident)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated API issue"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    // 5. Delete incident
    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldDeleteIncident() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Temporary service failure");
        incident.setDescription("Service is temporarily unavailable");
        incident.setSeverity("LOW");
        incident.setAffectedService("Notification Service");

        Incident savedIncident = incidentRepository.save(incident);

        mockMvc.perform(delete("/api/incidents/" + savedIncident.getId())
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/incidents/" + savedIncident.getId())
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isNotFound());
    }

    // 6. Validate invalid incident request
    @Test
    void shouldReturnBadRequestForInvalidIncident() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("");
        incident.setDescription("Invalid incident request");
        incident.setSeverity("HIGH");
        incident.setAffectedService("Payment Service");

        mockMvc.perform(post("/api/incidents")
                        .with(user("engineer").roles("ENGINEER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(incident)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.details.title").value("Title is required"));
    }

    // 7. Retrieve incident analytics
    @Test
    void shouldReturnIncidentAnalytics() throws Exception {
        Incident criticalIncident = new Incident();
        criticalIncident.setTitle("Payment outage");
        criticalIncident.setDescription("Payment service unavailable");
        criticalIncident.setSeverity("CRITICAL");
        criticalIncident.setAffectedService("Payment Service");
        criticalIncident.setStatus("OPEN");

        incidentRepository.save(criticalIncident);

        Incident highIncident = new Incident();
        highIncident.setTitle("Database latency");
        highIncident.setDescription("Database response time increased");
        highIncident.setSeverity("HIGH");
        highIncident.setAffectedService("Database Service");
        highIncident.setStatus("RESOLVED");

        incidentRepository.save(highIncident);

        mockMvc.perform(get("/api/incidents/analytics")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncidents").value(2))
                .andExpect(jsonPath("$.openIncidents").value(1))
                .andExpect(jsonPath("$.resolvedIncidents").value(1))
                .andExpect(jsonPath("$.criticalIncidents").value(1))
                .andExpect(jsonPath("$.highSeverityIncidents").value(1))
                .andExpect(jsonPath("$.incidentsBySeverity.CRITICAL").value(1))
                .andExpect(jsonPath("$.incidentsBySeverity.HIGH").value(1))
                .andExpect(jsonPath("$.incidentsByStatus.OPEN").value(1))
                .andExpect(jsonPath("$.incidentsByStatus.RESOLVED").value(1));
    }
}
