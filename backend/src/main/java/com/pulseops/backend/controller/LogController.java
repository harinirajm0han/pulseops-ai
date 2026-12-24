package com.pulseops.backend.controller;

import com.pulseops.backend.dto.LogAnalyticsResponse;
import com.pulseops.backend.dto.LogAnomalyResponse;
import com.pulseops.backend.dto.LogEntryResponse;
import com.pulseops.backend.dto.LogIngestionRequest;
import com.pulseops.backend.dto.LogPatternResponse;
import com.pulseops.backend.service.LogAnalysisService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/logs")
@Validated
public class LogController {

    private final LogAnalysisService logAnalysisService;

    public LogController(LogAnalysisService logAnalysisService) {
        this.logAnalysisService = logAnalysisService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LogEntryResponse ingest(@Valid @RequestBody LogIngestionRequest request) {
        return logAnalysisService.ingest(request);
    }

    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public List<LogEntryResponse> ingestBatch(
            @RequestBody
            @NotEmpty
            @Size(max = 100)
            List<@Valid LogIngestionRequest> requests
    ) {
        return logAnalysisService.ingestBatch(requests);
    }

    @GetMapping
    public List<LogEntryResponse> getLogs(
            @RequestParam(required = false) String serviceName,
            @RequestParam(required = false) String level,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return logAnalysisService.getLogs(serviceName, level, page, size);
    }

    @GetMapping("/analytics")
    public LogAnalyticsResponse getAnalytics() {
        return logAnalysisService.getAnalytics();
    }

    @GetMapping("/patterns")
    public List<LogPatternResponse> getPatterns() {
        return logAnalysisService.getPatterns();
    }

    @GetMapping("/anomalies")
    public List<LogAnomalyResponse> getAnomalies() {
        return logAnalysisService.getAnomalies();
    }

    @GetMapping("/incidents/{incidentId}")
    public List<LogEntryResponse> getIncidentLogs(@PathVariable Long incidentId) {
        return logAnalysisService.getIncidentLogs(incidentId);
    }
}
