package com.pulseops.backend.repository;

import com.pulseops.backend.entity.MonitoredService;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitoredServiceRepository
        extends JpaRepository<MonitoredService, Long> {

    boolean existsByNameIgnoreCase(String name);
}
