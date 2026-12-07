
package com.uptimeops.platform.controller;

import com.uptimeops.platform.dto.AvailabilityResponse;
import com.uptimeops.platform.dto.HealthCheckResponse;
import com.uptimeops.platform.dto.HealthSummaryResponse;

import com.uptimeops.platform.service.HealthHistoryService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/applications/{id}")
public class HealthHistoryController {

    private final HealthHistoryService healthHistoryService;

    public HealthHistoryController(
            HealthHistoryService healthHistoryService) {

        this.healthHistoryService = healthHistoryService;
    }

    // Retrieve the latest 50 health-check records
    @GetMapping("/health-checks")
    public ResponseEntity<List<HealthCheckResponse>>
            getHealthChecks(

                    @PathVariable("id") Long id) {

        return ResponseEntity.ok(
                healthHistoryService.getHealthChecks(id)
        );
    }

    // Retrieve sampled availability
    @GetMapping("/availability")
    public ResponseEntity<AvailabilityResponse>
            getAvailability(

                    @PathVariable("id") Long id,

                    @RequestParam(
                        name = "hours",
                        defaultValue = "24"
                    ) int hours) {

        return ResponseEntity.ok(
                healthHistoryService.getAvailability(
                        id, hours)
        );
    }

    // Retrieve complete application health statistics
    @GetMapping("/health-summary")
    public ResponseEntity<HealthSummaryResponse>
            getHealthSummary(

                    @PathVariable("id") Long id,

                    @RequestParam(
                        name = "hours",
                        defaultValue = "24"
                    ) int hours) {

        return ResponseEntity.ok(
                healthHistoryService.getHealthSummary(
                        id, hours)
        );
    }
}
