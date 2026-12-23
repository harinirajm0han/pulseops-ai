package com.pulseops.backend.service;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.Incident;

public interface RcaAiProvider {

    AiRcaResult analyze(Incident incident, IncidentAnalysisResponse baseline);
}
