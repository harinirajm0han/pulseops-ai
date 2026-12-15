package com.pulseops.backend.repository;

import com.pulseops.backend.entity.HealthCheck;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HealthCheckRepository extends JpaRepository<HealthCheck, Long> {

    Optional<HealthCheck>
    findTopByMonitoredServiceIdOrderByCheckedAtDesc(Long serviceId);

    List<HealthCheck> findByMonitoredServiceIdOrderByCheckedAtDesc(
        Long serviceId,
        Pageable pageable
    );

    long deleteByCheckedAtBefore(LocalDateTime cutoff);
}
