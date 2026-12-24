package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.Incident;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class IncidentAnalysisService {

    private static final Logger log =
            LoggerFactory.getLogger(IncidentAnalysisService.class);

    private final DeterministicIncidentAnalysisService deterministicAnalysisService;
    private final RcaAiProvider aiProvider;
    private final LogAnalysisService logAnalysisService;
    private final boolean aiEnabled;

    public IncidentAnalysisService(
            DeterministicIncidentAnalysisService deterministicAnalysisService,
            RcaAiProvider aiProvider,
            LogAnalysisService logAnalysisService,
            @Value("${pulseops.ai.enabled:false}") boolean aiEnabled
    ) {
        this.deterministicAnalysisService = deterministicAnalysisService;
        this.aiProvider = aiProvider;
        this.logAnalysisService = logAnalysisService;
        this.aiEnabled = aiEnabled;
    }

    public IncidentAnalysisResponse analyze(Incident incident) {
        IncidentAnalysisResponse baseline = deterministicAnalysisService.analyze(incident);
        baseline = logAnalysisService.enrichWithLogEvidence(incident, baseline);
        if (!aiEnabled) {
            return baseline;
        }

        try {
            AiRcaResult aiResult = aiProvider.analyze(incident, baseline);
            return new IncidentAnalysisResponse(
                    baseline.incidentId(),
                    baseline.incidentTitle(),
                    baseline.affectedService(),
                    aiResult.probableCause(),
                    aiResult.confidence(),
                    aiResult.summary(),
                    baseline.serviceStatus(),
                    baseline.evidence(),
                    aiResult.recommendations(),
                    LocalDateTime.now()
            );
        } catch (Exception exception) {
            log.warn(
                    "AI RCA unavailable for incident {}. Using deterministic analysis.",
                    incident.getId(),
                    exception
            );
            return baseline;
        }
    }
}
