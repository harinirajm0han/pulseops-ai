package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.Incident;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeminiRcaAiProviderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> apiKeyHeader = new AtomicReference<>();
    private final AtomicReference<String> requestPath = new AtomicReference<>();
    private HttpServer server;

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            apiKeyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            requestPath.set(exchange.getRequestURI().getPath());
            requestBody.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8
            ));

            String content = """
                    {"probableCause":"Possible pool exhaustion",
                    "confidence":"high",
                    "summary":"Investigate database connection saturation.",
                    "recommendations":["Inspect connection pool metrics."]}
                    """;
            byte[] response = objectMapper.writeValueAsBytes(Map.of(
                    "candidates",
                    List.of(Map.of(
                            "content",
                            Map.of("parts", List.of(Map.of("text", content)))
                    ))
            ));

            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void shouldSendEvidenceAndParseStructuredProviderResponse() throws Exception {
        GeminiRcaAiProvider provider = new GeminiRcaAiProvider(
                objectMapper,
                "test-api-key",
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "test-model"
        );

        AiRcaResult result = provider.analyze(createIncident(), createBaseline());

        assertEquals("Possible pool exhaustion", result.probableCause());
        assertEquals("HIGH", result.confidence());
        assertEquals(List.of("Inspect connection pool metrics."), result.recommendations());
        assertEquals("test-api-key", apiKeyHeader.get());
        assertEquals(
                "/v1beta/models/test-model:generateContent",
                requestPath.get()
        );

        JsonNode request = objectMapper.readTree(requestBody.get());
        assertEquals(
                "application/json",
                request.path("generationConfig").path("responseMimeType").stringValue()
        );

        String prompt = request.path("contents")
                .path(0)
                .path("parts")
                .path(0)
                .path("text")
                .stringValue();
        assertTrue(prompt.contains("Latest health-check status: DOWN"));
        assertTrue(prompt.contains("Payment requests are failing."));
    }

    @Test
    void shouldRejectMissingApiKeyBeforeMakingARequest() {
        GeminiRcaAiProvider provider = new GeminiRcaAiProvider(
                objectMapper,
                " ",
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "test-model"
        );

        assertThrows(
                IllegalStateException.class,
                () -> provider.analyze(createIncident(), createBaseline())
        );
        assertNull(requestBody.get());
    }

    private Incident createIncident() {
        Incident incident = new Incident();
        incident.setId(1L);
        incident.setTitle("Payment API unavailable");
        incident.setDescription("Payment requests are failing.");
        incident.setAffectedService("Payment Service");
        incident.setSeverity("CRITICAL");
        incident.setStatus("OPEN");
        return incident;
    }

    private IncidentAnalysisResponse createBaseline() {
        return new IncidentAnalysisResponse(
                1L,
                "Payment API unavailable",
                "Payment Service",
                "Service unavailability",
                "MEDIUM",
                "The latest health check reports that the service is DOWN.",
                "DOWN",
                List.of("Latest health-check status: DOWN"),
                List.of("Inspect service logs."),
                null
        );
    }
}
