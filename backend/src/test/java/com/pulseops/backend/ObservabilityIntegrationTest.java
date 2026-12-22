package com.pulseops.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ObservabilityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exposesHealthAndApplicationInfo() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("PulseOps AI"));
    }

    @Test
    void exposesApplicationAndStandardPrometheusMetrics() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "pulseops_incidents{"
                )))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "pulseops_monitored_services{"
                )))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "pulseops_health_checks{"
                )))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "jvm_memory_used_bytes"
                )));
    }

    @Test
    void doesNotExposeUnconfiguredActuatorEndpoints() throws Exception {
        mockMvc.perform(get("/actuator/env")
                        .with(user("engineer").roles("ENGINEER")))
                .andExpect(status().isNotFound());
    }
}
