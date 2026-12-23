
package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalyticsResponse;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.event.IncidentNotificationEvent;
import com.pulseops.backend.exception.IncidentNotFoundException;
import com.pulseops.backend.repository.IncidentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private IncidentService incidentService;

    private Incident incident;

    @BeforeEach
    void setUp() {
        incident = new Incident();
        incident.setId(1L);
        incident.setTitle("High API latency");
        incident.setDescription("Response time exceeded 3 seconds");
        incident.setSeverity("HIGH");
        incident.setAffectedService("Payment Service");
        incident.setStatus("OPEN");
    }

    @Test
    void shouldCreateIncident() {
        when(incidentRepository.save(any(Incident.class)))
                .thenReturn(incident);

        Incident result = incidentService.createIncident(incident);

        assertNotNull(result);
        assertEquals("High API latency", result.getTitle());
        assertEquals("OPEN", result.getStatus());

        verify(incidentRepository, times(1)).save(incident);
        ArgumentCaptor<IncidentNotificationEvent> eventCaptor =
                ArgumentCaptor.forClass(IncidentNotificationEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals("CREATED", eventCaptor.getValue().eventType());
    }

    @Test
    void shouldReturnAllIncidents() {
        when(incidentRepository.findAll())
                .thenReturn(List.of(incident));

        List<Incident> result = incidentService.getAllIncidents();

        assertEquals(1, result.size());
        assertEquals("High API latency", result.get(0).getTitle());

        verify(incidentRepository, times(1)).findAll();
    }

    @Test
    void shouldReturnIncidentById() {
        when(incidentRepository.findById(1L))
                .thenReturn(Optional.of(incident));

        Incident result = incidentService.getIncidentById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("High API latency", result.getTitle());

        verify(incidentRepository, times(1)).findById(1L);
    }

    @Test
    void shouldThrowExceptionWhenIncidentNotFound() {
        when(incidentRepository.findById(999L))
                .thenReturn(Optional.empty());

        IncidentNotFoundException exception = assertThrows(
                IncidentNotFoundException.class,
                () -> incidentService.getIncidentById(999L)
        );

        assertEquals(
                "Incident not found with ID: 999",
                exception.getMessage()
        );

        verify(incidentRepository, times(1)).findById(999L);
    }

    @Test
    void shouldUpdateIncident() {
        Incident updatedIncident = new Incident();
        updatedIncident.setTitle("Updated API latency");
        updatedIncident.setDescription("Latency increased to 5 seconds");
        updatedIncident.setSeverity("CRITICAL");
        updatedIncident.setAffectedService("Payment Service");
        updatedIncident.setStatus("IN_PROGRESS");

        when(incidentRepository.findById(1L))
                .thenReturn(Optional.of(incident));

        when(incidentRepository.save(any(Incident.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Incident result = incidentService.updateIncident(1L, updatedIncident);

        assertEquals("Updated API latency", result.getTitle());
        assertEquals("CRITICAL", result.getSeverity());
        assertEquals("IN_PROGRESS", result.getStatus());

        verify(incidentRepository).findById(1L);
        verify(incidentRepository).save(incident);
        ArgumentCaptor<IncidentNotificationEvent> eventCaptor =
                ArgumentCaptor.forClass(IncidentNotificationEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals("UPDATED", eventCaptor.getValue().eventType());
        assertEquals("HIGH", eventCaptor.getValue().previousSeverity());
        assertEquals("OPEN", eventCaptor.getValue().previousStatus());
    }

    @Test
    void shouldNotNotifyWhenOnlyDescriptionChanges() {
        Incident updatedIncident = new Incident();
        updatedIncident.setTitle("High API latency");
        updatedIncident.setDescription("Updated description");
        updatedIncident.setSeverity("HIGH");
        updatedIncident.setAffectedService("Payment Service");
        updatedIncident.setStatus("OPEN");

        when(incidentRepository.findById(1L))
                .thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(Incident.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        incidentService.updateIncident(1L, updatedIncident);

        verify(eventPublisher, never()).publishEvent(
                any(IncidentNotificationEvent.class)
        );
    }

    @Test
    void shouldNotNotifyWhenOnlyTitleChanges() {
        Incident updatedIncident = new Incident();
        updatedIncident.setTitle("Updated API latency");
        updatedIncident.setDescription(incident.getDescription());
        updatedIncident.setSeverity(incident.getSeverity());
        updatedIncident.setAffectedService(incident.getAffectedService());
        updatedIncident.setStatus(incident.getStatus());

        when(incidentRepository.findById(1L))
                .thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(Incident.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        incidentService.updateIncident(1L, updatedIncident);

        verify(eventPublisher, never()).publishEvent(
                any(IncidentNotificationEvent.class)
        );
    }

    @Test
    void shouldNotifyWhenOnlySeverityChanges() {
        assertUpdateNotifies("CRITICAL", "OPEN");
    }

    @Test
    void shouldNotifyWhenOnlyStatusChanges() {
        assertUpdateNotifies("HIGH", "IN_PROGRESS");
    }

    @Test
    void shouldDeleteIncident() {
        when(incidentRepository.findById(1L))
                .thenReturn(Optional.of(incident));

        doNothing().when(incidentRepository).delete(incident);

        assertDoesNotThrow(() -> incidentService.deleteIncident(1L));

        verify(incidentRepository, times(1)).findById(1L);
        verify(incidentRepository, times(1)).delete(incident);
    }

    @Test
    void shouldReturnIncidentAnalytics() {
        when(incidentRepository.count()).thenReturn(3L);
        when(incidentRepository.countByStatus("OPEN")).thenReturn(1L);
        when(incidentRepository.countByStatus("RESOLVED")).thenReturn(2L);
        when(incidentRepository.countBySeverity("CRITICAL")).thenReturn(1L);
        when(incidentRepository.countBySeverity("HIGH")).thenReturn(2L);
        when(incidentRepository.countIncidentsBySeverity())
                .thenReturn(List.<Object[]>of(
                        new Object[]{"CRITICAL", 1L},
                        new Object[]{"HIGH", 2L}
                ));
        when(incidentRepository.countIncidentsByStatus())
                .thenReturn(List.<Object[]>of(
                        new Object[]{"OPEN", 1L},
                        new Object[]{"RESOLVED", 2L}
                ));

        IncidentAnalyticsResponse result = incidentService.getIncidentAnalytics();

        assertEquals(3L, result.getTotalIncidents());
        assertEquals(1L, result.getOpenIncidents());
        assertEquals(2L, result.getResolvedIncidents());
        assertEquals(1L, result.getCriticalIncidents());
        assertEquals(2L, result.getHighSeverityIncidents());
        assertEquals(
                java.util.Map.of("CRITICAL", 1L, "HIGH", 2L),
                result.getIncidentsBySeverity()
        );
        assertEquals(
                java.util.Map.of("OPEN", 1L, "RESOLVED", 2L),
                result.getIncidentsByStatus()
        );
    }

    private void assertUpdateNotifies(String severity, String status) {
        Incident updatedIncident = new Incident();
        updatedIncident.setTitle(incident.getTitle());
        updatedIncident.setDescription(incident.getDescription());
        updatedIncident.setSeverity(severity);
        updatedIncident.setAffectedService(incident.getAffectedService());
        updatedIncident.setStatus(status);

        when(incidentRepository.findById(1L))
                .thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(Incident.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        incidentService.updateIncident(1L, updatedIncident);

        verify(eventPublisher).publishEvent(
                any(IncidentNotificationEvent.class)
        );
    }
}

