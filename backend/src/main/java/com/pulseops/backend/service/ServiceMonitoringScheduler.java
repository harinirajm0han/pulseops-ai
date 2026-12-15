package com.pulseops.backend.service;

import com.pulseops.backend.entity.MonitoredService;
import com.pulseops.backend.exception.ServiceTargetNotAllowedException;
import com.pulseops.backend.repository.MonitoredServiceRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ServiceMonitoringScheduler {

    private static final Logger logger =
        LoggerFactory.getLogger(ServiceMonitoringScheduler.class);

    private final MonitoredServiceRepository serviceRepository;
    private final ServiceMonitoringService monitoringService;
    private final int historyRetentionDays;

    public ServiceMonitoringScheduler(
            MonitoredServiceRepository serviceRepository,
            ServiceMonitoringService monitoringService,
            @Value("${pulseops.monitoring.history-retention-days:30}")
            int historyRetentionDays) {
        this.serviceRepository = serviceRepository;
        this.monitoringService = monitoringService;
        this.historyRetentionDays = historyRetentionDays;
    }

    @Scheduled(fixedDelayString = "${pulseops.monitoring.interval-ms:30000}")
    public void monitorAllServices() {
        for (MonitoredService service : serviceRepository.findAll()) {
            try {
                monitoringService.checkServiceScheduled(service.getId());
            } catch (ServiceTargetNotAllowedException exception) {
                logger.warn(
                    "Skipping health check for service {}: {}",
                    service.getId(),
                    exception.getMessage()
                );
            } catch (DataAccessException exception) {
                logger.error(
                    "Could not persist health check for service {}",
                    service.getId(),
                    exception
                );
            }
        }
    }

    @Scheduled(cron = "${pulseops.monitoring.history-cleanup-cron:0 0 3 * * *}")
    public void cleanExpiredHistory() {
        long deleted = monitoringService.deleteExpiredHistory(
            historyRetentionDays
        );
        if (deleted > 0) {
            logger.info("Removed {} expired service health checks", deleted);
        }
    }
}
