package com.pulseops.backend.service;

import com.pulseops.backend.dto.CreateMonitoredServiceRequest;
import com.pulseops.backend.dto.HealthCheckResponse;
import com.pulseops.backend.dto.ServiceHealthResponse;
import com.pulseops.backend.entity.HealthCheck;
import com.pulseops.backend.entity.MonitoredService;
import com.pulseops.backend.exception.MonitoredServiceNotFoundException;
import com.pulseops.backend.repository.HealthCheckRepository;
import com.pulseops.backend.repository.MonitoredServiceRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class ServiceMonitoringService {

    private static final int HISTORY_LIMIT = 100;
    private static final Duration MANUAL_CHECK_COOLDOWN =
        Duration.ofSeconds(10);

    private final MonitoredServiceRepository serviceRepository;
    private final HealthCheckRepository healthRepository;
    private final ServiceUrlPolicy serviceUrlPolicy;
    private final RestClient restClient;
    private final int maxServices;
    private final ConcurrentHashMap<Long, Instant> lastManualCheckAt =
        new ConcurrentHashMap<>();

    public ServiceMonitoringService(
            MonitoredServiceRepository serviceRepository,
            HealthCheckRepository healthRepository,
            ServiceUrlPolicy serviceUrlPolicy,
            @Value("${pulseops.monitoring.connect-timeout-ms:2000}")
            long connectTimeoutMs,
            @Value("${pulseops.monitoring.read-timeout-ms:5000}")
            long readTimeoutMs,
            @Value("${pulseops.monitoring.max-services:20}")
            int maxServices) {
        this.serviceRepository = serviceRepository;
        this.healthRepository = healthRepository;
        this.serviceUrlPolicy = serviceUrlPolicy;
        this.maxServices = maxServices;

        HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(connectTimeoutMs))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
        JdkClientHttpRequestFactory requestFactory =
            new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
            .requestFactory(requestFactory)
            .build();
    }

    public MonitoredService createService(
            CreateMonitoredServiceRequest request) {
        URI target = serviceUrlPolicy.validate(request.url());
        if (serviceRepository.existsByNameIgnoreCase(request.name())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "A monitored service with this name already exists."
            );
        }
        if (serviceRepository.count() >= maxServices) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "The configured monitored-service limit has been reached."
            );
        }

        MonitoredService service = new MonitoredService();
        service.setName(request.name().trim());
        service.setUrl(target.toString());
        service.setThresholdMs(
            request.thresholdMs() == null ? 1000L : request.thresholdMs()
        );

        return serviceRepository.save(service);
    }

    @Transactional(readOnly = true)
    public List<ServiceHealthResponse> getAllServices() {
        return serviceRepository.findAll()
            .stream()
            .map(this::toServiceResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public ServiceHealthResponse getService(Long id) {
        return toServiceResponse(findService(id));
    }

    @Transactional
    public HealthCheckResponse checkService(Long id) {
        MonitoredService service = findService(id);
        enforceManualCheckCooldown(id);
        return performHealthCheck(service);
    }

    @Transactional
    public HealthCheckResponse checkServiceScheduled(Long id) {
        return performHealthCheck(findService(id));
    }

    private HealthCheckResponse performHealthCheck(
            MonitoredService service) {
        URI target = serviceUrlPolicy.validate(service.getUrl());

        long start = System.nanoTime();
        Integer httpStatus = null;
        Integer responseTime = null;
        String status;
        String message;

        try {
            httpStatus = restClient.get()
                .uri(target)
                .exchange((request, response) ->
                    response.getStatusCode().value()
                );
            responseTime = elapsedMillis(start);

            if (httpStatus >= 200 && httpStatus < 300
                    && responseTime <= service.getThresholdMs()) {
                status = "HEALTHY";
                message = "Service is responding normally";
            } else {
                status = "DEGRADED";
                message = httpStatus < 200 || httpStatus >= 300
                    ? "Service returned HTTP " + httpStatus
                    : "Response time exceeded configured threshold";
            }
        } catch (RestClientException exception) {
            responseTime = elapsedMillis(start);
            status = "DOWN";
            message = "Service is unreachable";
        }

        HealthCheck check = new HealthCheck();
        check.setMonitoredService(service);
        check.setStatus(status);
        check.setResponseTimeMs(responseTime);
        check.setHttpStatus(httpStatus);
        check.setMessage(message);

        return toHealthResponse(healthRepository.save(check), service);
    }

    @Transactional(readOnly = true)
    public ServiceHealthResponse getLatestHealth(Long id) {
        return toServiceResponse(findService(id));
    }

    @Transactional(readOnly = true)
    public List<HealthCheckResponse> getHistory(Long id) {
        findService(id);

        return healthRepository
            .findByMonitoredServiceIdOrderByCheckedAtDesc(
                id,
                PageRequest.of(0, HISTORY_LIMIT)
            )
            .stream()
            .map(this::toHealthResponse)
            .toList();
    }

    @Transactional
    public long deleteExpiredHistory(int retentionDays) {
        return healthRepository.deleteByCheckedAtBefore(
            LocalDateTime.now().minusDays(retentionDays)
        );
    }

    private MonitoredService findService(Long id) {
        return serviceRepository.findById(id)
            .orElseThrow(() -> new MonitoredServiceNotFoundException(id));
    }

    private void enforceManualCheckCooldown(Long serviceId) {
        Instant now = Instant.now();
        AtomicBoolean allowed = new AtomicBoolean();

        lastManualCheckAt.compute(serviceId, (id, lastCheck) -> {
            if (lastCheck == null
                    || Duration.between(lastCheck, now)
                        .compareTo(MANUAL_CHECK_COOLDOWN) >= 0) {
                allowed.set(true);
                return now;
            }
            return lastCheck;
        });

        if (!allowed.get()) {
            throw new ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Wait before requesting another manual health check."
            );
        }
    }

    private ServiceHealthResponse toServiceResponse(
            MonitoredService service) {
        HealthCheck latest = healthRepository
            .findTopByMonitoredServiceIdOrderByCheckedAtDesc(service.getId())
            .orElse(null);

        return new ServiceHealthResponse(
            service.getId(),
            service.getName(),
            service.getUrl(),
            service.getThresholdMs(),
            latest == null ? "UNKNOWN" : latest.getStatus(),
            latest == null ? null : latest.getResponseTimeMs(),
            latest == null ? null : latest.getHttpStatus(),
            latest == null
                ? "Awaiting first health check"
                : latest.getMessage(),
            latest == null ? null : latest.getCheckedAt()
        );
    }

    private HealthCheckResponse toHealthResponse(HealthCheck check) {
        return toHealthResponse(check, check.getMonitoredService());
    }

    private HealthCheckResponse toHealthResponse(
            HealthCheck check,
            MonitoredService service) {
        return new HealthCheckResponse(
            check.getId(),
            service.getId(),
            service.getName(),
            check.getStatus(),
            check.getResponseTimeMs(),
            check.getHttpStatus(),
            check.getMessage(),
            check.getCheckedAt()
        );
    }

    private static int elapsedMillis(long start) {
        return Math.toIntExact(
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
        );
    }
}
