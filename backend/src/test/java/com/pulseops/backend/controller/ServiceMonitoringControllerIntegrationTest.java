package com.pulseops.backend.controller;

import tools.jackson.databind.ObjectMapper;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ENGINEER")
@Transactional
class ServiceMonitoringControllerIntegrationTest {

    private static final HttpServer HEALTH_SERVER = startHealthServer();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void monitoringProperties(DynamicPropertyRegistry registry) {
        registry.add(
            "pulseops.monitoring.allowed-hosts",
            () -> "localhost:" + HEALTH_SERVER.getAddress().getPort()
        );
        registry.add(
            "pulseops.monitoring.interval-ms",
            () -> "3600000"
        );
    }

    @AfterAll
    static void stopHealthServer() {
        HEALTH_SERVER.stop(0);
    }

    @Test
    void registersServiceChecksItAndReturnsHealthHistory()
            throws Exception {
        long id = createService("Test Service", "/healthy", 3000L);

        mockMvc.perform(get("/api/services/" + id)
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UNKNOWN"))
            .andExpect(jsonPath("$.message").value(
                "Awaiting first health check"
            ));

        mockMvc.perform(post("/api/services/" + id + "/health-check")
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("HEALTHY"))
            .andExpect(jsonPath("$.httpStatus").value(200));

        mockMvc.perform(post("/api/services/" + id + "/health-check")
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isTooManyRequests());

        mockMvc.perform(get("/api/services")
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("HEALTHY"));

        mockMvc.perform(get("/api/services/" + id + "/history")
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("HEALTHY"))
            .andExpect(jsonPath("$[0].serviceId").value(id));
    }

    @Test
    void classifiesNonSuccessHttpResponsesAsDegraded() throws Exception {
        long id = createService("Degraded Service", "/unavailable", 3000L);

        mockMvc.perform(post("/api/services/" + id + "/health-check")
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DEGRADED"))
            .andExpect(jsonPath("$.httpStatus").value(503));
    }

    @Test
    void classifiesUnreachableServiceAsDown() throws Exception {
        long id = createService("Unreachable Service", "/unreachable", 3000L);

        mockMvc.perform(post("/api/services/" + id + "/health-check")
                .with(user("engineer").roles("ENGINEER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DOWN"));
    }

    @Test
    void rejectsHostnamesNotInTheAdministratorAllowlist() throws Exception {
        String request = objectMapper.writeValueAsString(
            new ServiceRequest(
                "Unapproved Service",
                "https://other.example.test/health",
                3000L
            )
        );

        mockMvc.perform(post("/api/services")
                .with(user("engineer").roles("ENGINEER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value(
                "Monitoring Target Not Allowed"
            ));
    }

    @Test
    void rejectsNonPositiveThresholds() throws Exception {
        String request = objectMapper.writeValueAsString(
            new ServiceRequest(
                "Test Service",
                "https://health.example.test/health",
                0L
            )
        );

        mockMvc.perform(post("/api/services")
                .with(user("engineer").roles("ENGINEER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Validation Failed"));
    }

    private long createService(String name, String path, long thresholdMs)
            throws Exception {
        String request = objectMapper.writeValueAsString(
            new ServiceRequest(
                name,
                "http://localhost:"
                    + HEALTH_SERVER.getAddress().getPort()
                    + path,
                thresholdMs
            )
        );

        MvcResult result = mockMvc.perform(post("/api/services")
                .with(user("engineer").roles("ENGINEER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andReturn();

        return objectMapper.readTree(
            result.getResponse().getContentAsString()
        ).get("id").asLong();
    }

    private static HttpServer startHealthServer() {
        try {
            HttpServer server = HttpServer.create(
                new InetSocketAddress("localhost", 0),
                0
            );
            server.createContext("/healthy", exchange -> {
                byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.createContext("/unavailable", exchange -> {
                byte[] body = "unavailable".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(503, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.createContext("/unreachable", exchange -> exchange.close());
            server.start();
            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record ServiceRequest(String name, String url, Long thresholdMs) {
    }
}
