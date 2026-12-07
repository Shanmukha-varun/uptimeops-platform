
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.IncidentResponse;
import com.uptimeops.platform.service.IncidentService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(
            IncidentService incidentService) {

        this.incidentService = incidentService;
    }

    @GetMapping("/incidents")
    public List<IncidentResponse> getAllIncidents() {

        return incidentService.getAllIncidents();
    }

    @GetMapping("/incidents/{id}")
    public IncidentResponse getIncidentById(
            @PathVariable Long id) {

        return incidentService.getIncidentById(id);
    }

    @GetMapping("/applications/{id}/incidents")
    public List<IncidentResponse> getApplicationIncidents(
            @PathVariable Long id) {

        return incidentService
                .getApplicationIncidents(id);
    }
}
