package com.pulseops.backend.repository;

import com.pulseops.backend.entity.LogEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface LogEntryRepository extends JpaRepository<LogEntry, Long> {

    @Query("""
            SELECT l FROM LogEntry l
            WHERE (:serviceName IS NULL OR LOWER(l.serviceName) = LOWER(:serviceName))
              AND (:level IS NULL OR l.level = :level)
            ORDER BY l.occurredAt DESC
            """)
    List<LogEntry> search(
            @Param("serviceName") String serviceName,
            @Param("level") String level,
            Pageable pageable
    );

    long countByOccurredAtBetween(LocalDateTime start, LocalDateTime end);

    long countByLevelAndOccurredAtBetween(
            String level,
            LocalDateTime start,
            LocalDateTime end
    );

    @Query("""
            SELECT COUNT(DISTINCT l.fingerprint) FROM LogEntry l
            WHERE l.occurredAt BETWEEN :start AND :end
            """)
    long countDistinctFingerprintsBetween(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("""
            SELECT l.serviceName, l.level, l.fingerprint, MIN(l.message),
                   COUNT(l), MAX(l.occurredAt)
            FROM LogEntry l
            WHERE l.level IN ('ERROR', 'WARN')
              AND l.occurredAt BETWEEN :start AND :end
            GROUP BY l.serviceName, l.level, l.fingerprint
            ORDER BY COUNT(l) DESC
            """)
    List<Object[]> findPatternsBetween(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable
    );

    @Query("""
            SELECT l.serviceName,
                   SUM(CASE WHEN l.occurredAt >= :currentStart THEN 1 ELSE 0 END),
                   SUM(CASE WHEN l.occurredAt < :currentStart THEN 1 ELSE 0 END)
            FROM LogEntry l
            WHERE l.level = 'ERROR'
              AND l.occurredAt >= :baselineStart
              AND l.occurredAt <= :now
            GROUP BY l.serviceName
            """)
    List<Object[]> findErrorCountsByService(
            @Param("baselineStart") LocalDateTime baselineStart,
            @Param("currentStart") LocalDateTime currentStart,
            @Param("now") LocalDateTime now
    );

    List<LogEntry>
    findByServiceNameIgnoreCaseAndOccurredAtBetweenOrderByOccurredAtDesc(
            String serviceName,
            LocalDateTime start,
            LocalDateTime end,
            Pageable pageable
    );
}
