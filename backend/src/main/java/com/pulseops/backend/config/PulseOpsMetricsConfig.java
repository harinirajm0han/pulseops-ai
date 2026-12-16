package com.pulseops.backend.config;

import com.pulseops.backend.repository.HealthCheckRepository;
import com.pulseops.backend.repository.IncidentRepository;
import com.pulseops.backend.repository.MonitoredServiceRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PulseOpsMetricsConfig {

    public PulseOpsMetricsConfig(
            MeterRegistry registry,
            IncidentRepository incidentRepository,
            MonitoredServiceRepository monitoredServiceRepository,
            HealthCheckRepository healthCheckRepository) {

        Gauge.builder(
                "pulseops.incidents.total",
                incidentRepository,
                repository -> repository.count()
        )
        .description("Total number of incidents recorded in PulseOps")
        .register(registry);

        Gauge.builder(
                "pulseops.monitored.services.total",
                monitoredServiceRepository,
                repository -> repository.count()
        )
        .description("Total number of registered monitored services")
        .register(registry);

        Gauge.builder(
                "pulseops.health.checks.total",
                healthCheckRepository,
                repository -> repository.count()
        )
        .description("Total number of health check records")
        .register(registry);
    }
}
