package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.Incident;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IncidentAnalysisServiceTest {

    private DeterministicIncidentAnalysisService deterministic;
    private RcaAiProvider aiProvider;
    private LogAnalysisService logAnalysisService;
    private IncidentAnalysisService analysisService;
    private Incident incident;
    private IncidentAnalysisResponse baseline;

    @BeforeEach
    void setUp() {
        deterministic = mock(DeterministicIncidentAnalysisService.class);
        aiProvider = mock(RcaAiProvider.class);
        logAnalysisService = mock(LogAnalysisService.class);
        analysisService = new IncidentAnalysisService(
                deterministic, aiProvider, logAnalysisService, true
        );

        incident = new Incident();
        incident.setId(1L);
        incident.setTitle("Payment API unavailable");
        incident.setDescription("Payment requests are failing.");
        incident.setAffectedService("Payment Service");
        incident.setSeverity("CRITICAL");
        incident.setStatus("OPEN");

        baseline = new IncidentAnalysisResponse(
                1L,
                "Payment API unavailable",
                "Payment Service",
                "Service unavailability or connectivity failure",
                "MEDIUM",
                "The latest health check reports that the service is DOWN.",
                "DOWN",
                List.of("Latest health-check status: DOWN"),
                List.of("Inspect service logs."),
                LocalDateTime.now()
        );
        when(deterministic.analyze(incident)).thenReturn(baseline);
        when(logAnalysisService.enrichWithLogEvidence(incident, baseline))
                .thenReturn(baseline);
    }

    @Test
    void shouldReturnAiAnalysisAndPreserveMonitoringEvidence() {
        AiRcaResult aiResult = new AiRcaResult(
                "Possible database connection pool exhaustion",
                "HIGH",
                "Investigate database connectivity and pool saturation.",
                List.of("Inspect database connection pool metrics.")
        );
        when(aiProvider.analyze(incident, baseline)).thenReturn(aiResult);

        IncidentAnalysisResponse result = analysisService.analyze(incident);

        assertEquals(aiResult.probableCause(), result.probableCause());
        assertEquals(aiResult.confidence(), result.confidence());
        assertEquals(aiResult.summary(), result.summary());
        assertEquals(aiResult.recommendations(), result.recommendations());
        assertEquals(baseline.serviceStatus(), result.serviceStatus());
        assertEquals(baseline.evidence(), result.evidence());
        verify(logAnalysisService).enrichWithLogEvidence(incident, baseline);
        verify(aiProvider).analyze(incident, baseline);
    }

    @Test
    void shouldFallbackWhenAiProviderFails() {
        when(aiProvider.analyze(incident, baseline))
                .thenThrow(new IllegalStateException("Provider unavailable"));

        IncidentAnalysisResponse result = analysisService.analyze(incident);

        assertSame(baseline, result);
    }

    @Test
    void shouldSkipAiWhenDisabled() {
        IncidentAnalysisService disabledService =
                new IncidentAnalysisService(
                        deterministic, aiProvider, logAnalysisService, false
                );

        IncidentAnalysisResponse result = disabledService.analyze(incident);

        assertSame(baseline, result);
        verifyNoInteractions(aiProvider);
    }
}
