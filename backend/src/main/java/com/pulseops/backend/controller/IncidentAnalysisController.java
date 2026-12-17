package com.pulseops.backend.controller;

import com.pulseops.backend.dto.IncidentAnalysisResponse;
import com.pulseops.backend.entity.Incident;
import com.pulseops.backend.service.IncidentAnalysisService;
import com.pulseops.backend.service.IncidentService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
@CrossOrigin(origins = "*")
public class IncidentAnalysisController {

    private final IncidentService incidentService;
    private final IncidentAnalysisService incidentAnalysisService;

    public IncidentAnalysisController(
            IncidentService incidentService,
            IncidentAnalysisService incidentAnalysisService) {
        this.incidentService = incidentService;
        this.incidentAnalysisService = incidentAnalysisService;
    }

    @GetMapping("/{id}/analysis")
    public IncidentAnalysisResponse analyzeIncident(@PathVariable Long id) {
        Incident incident = incidentService.getIncidentById(id);
        return incidentAnalysisService.analyze(incident);
    }
}