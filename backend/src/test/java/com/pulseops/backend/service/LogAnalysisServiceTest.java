package com.pulseops.backend.service;

import com.pulseops.backend.dto.LogIngestionRequest;
import com.pulseops.backend.repository.IncidentRepository;
import com.pulseops.backend.repository.LogEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LogAnalysisServiceTest {

    private LogEntryRepository logRepository;
    private LogAnalysisService service;

    @BeforeEach
    void setUp() {
        logRepository = mock(LogEntryRepository.class);
        service = new LogAnalysisService(logRepository, mock(IncidentRepository.class));
    }

    @Test
    void shouldNormalizeWarningAndVariableNumbers() {
        when(logRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var first = service.ingest(new LogIngestionRequest(
                " Payment Service ",
                "WARNING",
                "Database timeout for request 123",
                LocalDateTime.now()
        ));
        var second = service.ingest(new LogIngestionRequest(
                "Payment Service",
                "WARN",
                "Database timeout for request 456",
                LocalDateTime.now()
        ));

        assertEquals("Payment Service", first.serviceName());
        assertEquals("WARN", first.level());
        assertEquals(first.fingerprint(), second.fingerprint());
    }

    @Test
    void shouldDetectOnlySustainedErrorVolumeAboveBaseline() {
        when(logRepository.findErrorCountsByService(any(), any(), any()))
                .thenReturn(Collections.singletonList(
                        new Object[]{"Payment Service", 5L, 0L}
                ));

        var anomalies = service.getAnomalies();

        assertEquals(1, anomalies.size());
        assertEquals("ERROR_SPIKE", anomalies.get(0).type());
        assertEquals(5, anomalies.get(0).currentErrorCount());
        assertEquals(5.0, anomalies.get(0).spikeRatio());

        when(logRepository.findErrorCountsByService(any(), any(), any()))
                .thenReturn(Collections.singletonList(
                        new Object[]{"Payment Service", 1L, 0L}
                ));
        assertTrue(service.getAnomalies().isEmpty());
    }
}
