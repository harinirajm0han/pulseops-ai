package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.dto.LogAnalyticsResponse;
import com.pulseops.backend.dto.LogAnomalyResponse;
import com.pulseops.backend.dto.LogEntryResponse;
import com.pulseops.backend.dto.LogIngestionRequest;
import com.pulseops.backend.dto.LogPatternResponse;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.entity.LogEntry;
import com.pulseops.backend.repository.IncidentRepository;
import com.pulseops.backend.repository.LogEntryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class LogAnalysisService {

    private static final int MAX_BATCH_SIZE = 100;
    private static final int MAX_RESULTS = 200;
    private static final int MAX_INCIDENT_LOGS = 100;
    private static final int RCA_LOG_EVIDENCE_LIMIT = 20;
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "(?i)\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b"
    );

    private final LogEntryRepository logRepository;
    private final IncidentRepository incidentRepository;

    public LogAnalysisService(
            LogEntryRepository logRepository,
            IncidentRepository incidentRepository
    ) {
        this.logRepository = logRepository;
        this.incidentRepository = incidentRepository;
    }

    public LogEntryResponse ingest(LogIngestionRequest request) {
        return toResponse(logRepository.save(toEntity(request)));
    }

    public List<LogEntryResponse> ingestBatch(List<LogIngestionRequest> requests) {
        if (requests == null || requests.isEmpty() || requests.size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException(
                    "Batch must contain between 1 and 100 log entries."
            );
        }

        List<LogEntry> entries = requests.stream().map(this::toEntity).toList();
        return logRepository.saveAll(entries).stream().map(this::toResponse).toList();
    }

    public List<LogEntryResponse> getLogs(
            String serviceName,
            String level,
            int page,
            int size
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("Page must not be negative.");
        }

        int safeSize = Math.min(Math.max(size, 1), MAX_RESULTS);
        String normalizedLevel = level == null || level.isBlank()
                ? null
                : normalizeLevel(level);
        String normalizedService = serviceName == null || serviceName.isBlank()
                ? null
                : serviceName.trim();

        return logRepository.search(
                        normalizedService,
                        normalizedLevel,
                        PageRequest.of(page, safeSize)
                ).stream()
                .map(this::toResponse)
                .toList();
    }

    public LogAnalyticsResponse getAnalytics() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusHours(24);

        long total = logRepository.countByOccurredAtBetween(start, now);
        long errors = logRepository.countByLevelAndOccurredAtBetween("ERROR", start, now);
        long warnings = logRepository.countByLevelAndOccurredAtBetween("WARN", start, now);
        long patterns = logRepository.countDistinctFingerprintsBetween(start, now);
        long anomalies = detectAnomalies(now).size();

        return new LogAnalyticsResponse(total, errors, warnings, patterns, anomalies);
    }

    public List<LogPatternResponse> getPatterns() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusHours(24);

        return logRepository.findPatternsBetween(start, now, PageRequest.of(0, 20))
                .stream()
                .map(row -> new LogPatternResponse(
                        (String) row[0],
                        (String) row[1],
                        (String) row[2],
                        (String) row[3],
                        ((Number) row[4]).longValue(),
                        (LocalDateTime) row[5]
                ))
                .toList();
    }

    public List<LogAnomalyResponse> getAnomalies() {
        return detectAnomalies(LocalDateTime.now());
    }

    public List<LogEntryResponse> getIncidentLogs(Long incidentId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Incident not found."
                ));

        LocalDateTime incidentTime = incident.getCreatedAt() != null
                ? incident.getCreatedAt()
                : LocalDateTime.now();
        List<LogEntry> logs =
                logRepository.findByServiceNameIgnoreCaseAndOccurredAtBetweenOrderByOccurredAtDesc(
                        incident.getAffectedService(),
                        incidentTime.minusMinutes(30),
                        incidentTime.plusHours(2),
                        PageRequest.of(0, MAX_INCIDENT_LOGS)
                );

        return logs.stream().map(this::toResponse).toList();
    }

    public IncidentAnalysisResponse enrichWithLogEvidence(
            Incident incident,
            IncidentAnalysisResponse baseline
    ) {
        List<LogEntryResponse> logs = getIncidentLogs(incident.getId());
        List<String> evidence = new ArrayList<>(baseline.evidence());
        evidence.add(
                "Application log correlation: "
                        + logs.size()
                        + " logs found for the affected service."
        );
        logs.stream()
                .filter(log -> "ERROR".equals(log.level()) || "WARN".equals(log.level()))
                .limit(RCA_LOG_EVIDENCE_LIMIT)
                .forEach(log -> evidence.add(
                        "Log [" + log.level() + "] " + log.occurredAt() + ": " + log.message()
                ));

        return new IncidentAnalysisResponse(
                baseline.incidentId(),
                baseline.incidentTitle(),
                baseline.affectedService(),
                baseline.probableCause(),
                baseline.confidence(),
                baseline.summary(),
                baseline.serviceStatus(),
                evidence,
                baseline.recommendations(),
                baseline.analyzedAt()
        );
    }

    private List<LogAnomalyResponse> detectAnomalies(LocalDateTime now) {
        LocalDateTime currentStart = now.minusMinutes(15);
        LocalDateTime baselineStart = now.minusMinutes(75);
        List<LogAnomalyResponse> anomalies = new ArrayList<>();

        for (Object[] row : logRepository.findErrorCountsByService(
                baselineStart, currentStart, now
        )) {
            String serviceName = (String) row[0];
            long currentErrors = ((Number) row[1]).longValue();
            long previousErrors = ((Number) row[2]).longValue();
            double baselineAverage = previousErrors / 4.0;

            boolean spike = currentErrors >= 5
                    && currentErrors >= Math.max(5, Math.ceil(baselineAverage * 2.5))
                    && currentErrors - baselineAverage >= 3;
            if (!spike) {
                continue;
            }

            double ratio = baselineAverage == 0
                    ? currentErrors
                    : currentErrors / baselineAverage;
            anomalies.add(new LogAnomalyResponse(
                    serviceName,
                    "ERROR_SPIKE",
                    currentErrors,
                    baselineAverage,
                    ratio,
                    now,
                    "Error volume in the last 15 minutes is unusually high "
                            + "compared with the previous 60-minute baseline."
            ));
        }

        return anomalies.stream()
                .sorted((first, second) ->
                        Long.compare(second.currentErrorCount(), first.currentErrorCount()))
                .toList();
    }

    private LogEntry toEntity(LogIngestionRequest request) {
        LogEntry entry = new LogEntry();
        entry.setServiceName(request.serviceName().trim());
        entry.setLevel(normalizeLevel(request.level()));
        entry.setMessage(request.message().trim());
        entry.setOccurredAt(request.timestamp() == null
                ? LocalDateTime.now()
                : request.timestamp());
        entry.setFingerprint(createFingerprint(entry.getMessage()));
        return entry;
    }

    private String normalizeLevel(String level) {
        String normalized = level.trim().toUpperCase(Locale.ROOT);
        if ("WARNING".equals(normalized)) {
            return "WARN";
        }
        if (!List.of("ERROR", "WARN", "INFO", "DEBUG", "TRACE").contains(normalized)) {
            throw new IllegalArgumentException("Level must be ERROR, WARN, INFO, DEBUG or TRACE.");
        }
        return normalized;
    }

    private String createFingerprint(String message) {
        String normalized = UUID_PATTERN.matcher(message)
                .replaceAll("<uuid>")
                .replaceAll("\\b\\d+\\b", "#")
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);

        if (normalized.isBlank()) {
            return "empty";
        }
        return normalized.length() > 128 ? normalized.substring(0, 128) : normalized;
    }

    private LogEntryResponse toResponse(LogEntry entry) {
        return new LogEntryResponse(
                entry.getId(),
                entry.getServiceName(),
                entry.getLevel(),
                entry.getMessage(),
                entry.getOccurredAt(),
                entry.getFingerprint()
        );
    }
}
