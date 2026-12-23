package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.HealthCheck;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.entity.MonitoredService;
import com.pulseops.backend.repository.HealthCheckRepository;
import com.pulseops.backend.repository.MonitoredServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DeterministicIncidentAnalysisServiceTest {

    private MonitoredServiceRepository monitoredServiceRepository;
    private HealthCheckRepository healthCheckRepository;
    private DeterministicIncidentAnalysisService analysisService;

    @BeforeEach
    void setUp() {
        monitoredServiceRepository = mock(MonitoredServiceRepository.class);
        healthCheckRepository = mock(HealthCheckRepository.class);
        analysisService = new DeterministicIncidentAnalysisService(
            monitoredServiceRepository,
            healthCheckRepository
        );
    }

    @Test
    void shouldReportInsufficientDataWhenServiceDoesNotExist() {
        Incident incident = createIncident();
        when(monitoredServiceRepository.findAll()).thenReturn(List.of());

        IncidentAnalysisResponse result = analysisService.analyze(incident);

        assertEquals("LOW", result.confidence());
        assertEquals("UNKNOWN", result.serviceStatus());
        assertTrue(result.probableCause().contains("Insufficient"));
        verifyNoInteractions(healthCheckRepository);
    }

    @Test
    void shouldIdentifyServiceOutageFromLatestHealthCheck() {
        Incident incident = createIncident();
        MonitoredService service = mock(MonitoredService.class);
        when(service.getId()).thenReturn(1L);
        when(service.getName()).thenReturn("Payment Service");

        HealthCheck healthCheck = mock(HealthCheck.class);
        when(healthCheck.getStatus()).thenReturn("DOWN");
        when(healthCheck.getMessage()).thenReturn("Connection refused");
        when(monitoredServiceRepository.findAll()).thenReturn(List.of(service));
        when(healthCheckRepository.findByMonitoredServiceIdOrderByCheckedAtDesc(
                eq(1L), any()))
            .thenReturn(List.of(healthCheck));

        IncidentAnalysisResponse result = analysisService.analyze(incident);

        assertEquals("DOWN", result.serviceStatus());
        assertEquals("MEDIUM", result.confidence());
        assertTrue(result.probableCause().contains("unavailability"));
        assertFalse(result.evidence().isEmpty());
        assertFalse(result.recommendations().isEmpty());
    }

    @Test
    void shouldReturnLowConfidenceWhenLatestHealthCheckIsHealthy() {
        Incident incident = createIncident();
        MonitoredService service = mock(MonitoredService.class);
        when(service.getId()).thenReturn(1L);
        when(service.getName()).thenReturn("Payment Service");

        HealthCheck healthCheck = mock(HealthCheck.class);
        when(healthCheck.getStatus()).thenReturn("HEALTHY");
        when(monitoredServiceRepository.findAll()).thenReturn(List.of(service));
        when(healthCheckRepository.findByMonitoredServiceIdOrderByCheckedAtDesc(
                eq(1L), any()))
            .thenReturn(List.of(healthCheck));

        IncidentAnalysisResponse result = analysisService.analyze(incident);

        assertEquals("HEALTHY", result.serviceStatus());
        assertEquals("LOW", result.confidence());
        assertTrue(result.probableCause().contains("No active"));
    }

    private Incident createIncident() {
        Incident incident = new Incident();
        incident.setId(1L);
        incident.setTitle("Payment API unavailable");
        incident.setDescription("Payment requests are failing.");
        incident.setAffectedService("Payment Service");
        incident.setSeverity("HIGH");
        incident.setStatus("OPEN");
        return incident;
    }
}