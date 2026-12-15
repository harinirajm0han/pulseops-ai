package com.pulseops.backend.controller;

import com.pulseops.backend.dto.CreateMonitoredServiceRequest;
import com.pulseops.backend.dto.HealthCheckResponse;
import com.pulseops.backend.dto.ServiceHealthResponse;
import com.pulseops.backend.entity.MonitoredService;
import com.pulseops.backend.service.ServiceMonitoringService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ServiceMonitoringController {

    private final ServiceMonitoringService monitoringService;

    public ServiceMonitoringController(
            ServiceMonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MonitoredService createService(
            @Valid @RequestBody CreateMonitoredServiceRequest request) {
        return monitoringService.createService(request);
    }

    @GetMapping
    public List<ServiceHealthResponse> getAllServices() {
        return monitoringService.getAllServices();
    }

    @GetMapping("/{id}")
    public ServiceHealthResponse getService(@PathVariable Long id) {
        return monitoringService.getService(id);
    }

    @GetMapping("/{id}/health")
    public ServiceHealthResponse getLatestHealth(@PathVariable Long id) {
        return monitoringService.getLatestHealth(id);
    }

    @PostMapping("/{id}/health-check")
    public HealthCheckResponse checkService(@PathVariable Long id) {
        return monitoringService.checkService(id);
    }

    @GetMapping("/{id}/history")
    public List<HealthCheckResponse> getHistory(@PathVariable Long id) {
        return monitoringService.getHistory(id);
    }
}
