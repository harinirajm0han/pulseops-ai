package com.pulseops.backend.controller;

import com.pulseops.backend.dto.LogIngestionRequest;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "pulseops.ai.enabled=false")
@AutoConfigureMockMvc
@WithMockUser(roles = "ENGINEER")
@Transactional
class LogControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IncidentRepository incidentRepository;

    @Test
    void shouldIngestAnalyzeFilterAndCorrelateLogs() throws Exception {
        Incident incident = new Incident();
        incident.setTitle("Payment errors");
        incident.setDescription("Payment requests are failing.");
        incident.setSeverity("HIGH");
        incident.setAffectedService("Payment Service");
        Incident savedIncident = incidentRepository.save(incident);

        LocalDateTime occurredAt = LocalDateTime.now();
        List<LogIngestionRequest> requests = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            requests.add(new LogIngestionRequest(
                    "Payment Service",
                    "ERROR",
                    "Payment failed for request " + index,
                    occurredAt
            ));
        }
        for (int index = 0; index < 2; index++) {
            requests.add(new LogIngestionRequest(
                    "Payment Service",
                    "WARNING",
                    "Cache miss for request " + index,
                    occurredAt
            ));
        }

        mockMvc.perform(post("/api/logs/batch")
                        .with(user("engineer").roles("ENGINEER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requests)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].level").value("ERROR"))
                .andExpect(jsonPath("$[5].level").value("WARN"));

        mockMvc.perform(get("/api/logs")
                        .with(user("engineer").roles("ENGINEER"))
                        .param("serviceName", "Payment Service")
                        .param("level", "WARNING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/logs/analytics")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLogs24h").value(7))
                .andExpect(jsonPath("$.errorCount24h").value(5))
                .andExpect(jsonPath("$.warningCount24h").value(2))
                .andExpect(jsonPath("$.uniquePatterns24h").value(2))
                .andExpect(jsonPath("$.anomalyCount").value(1));

        mockMvc.perform(get("/api/logs/patterns")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].occurrences").value(5));

        mockMvc.perform(get("/api/logs/anomalies")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("ERROR_SPIKE"))
                .andExpect(jsonPath("$[0].currentErrorCount").value(5));

        mockMvc.perform(get("/api/logs/incidents/" + savedIncident.getId())
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));

        String analysis = mockMvc.perform(
                        get("/api/incidents/" + savedIncident.getId() + "/analysis")
                                .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertTrue(analysis.contains("Log [ERROR]"));
        assertTrue(analysis.contains("Payment failed for request"));
    }

    @Test
    void shouldRejectUnsupportedSeverity() throws Exception {
        LogIngestionRequest request = new LogIngestionRequest(
                "Payment Service",
                "FATAL",
                "Payment failed",
                LocalDateTime.now()
        );

        mockMvc.perform(post("/api/logs")
                        .with(user("engineer").roles("ENGINEER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"));
    }
}
