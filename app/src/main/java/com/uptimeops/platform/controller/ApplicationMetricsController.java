
package com.uptimeops.platform.controller;

import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.exception.ApplicationException;
import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.service.PrometheusMetricsService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/applications")
public class ApplicationMetricsController {

    private final ApplicationRepository applicationRepository;

    private final PrometheusMetricsService metricsService;

    public ApplicationMetricsController(

            ApplicationRepository applicationRepository,

            PrometheusMetricsService metricsService) {

        this.applicationRepository =
                applicationRepository;

        this.metricsService = metricsService;
    }

    @GetMapping("/{id}/metrics")
    public Map<String, Object> getMetrics(
            @PathVariable Long id) {

        Application application =
                applicationRepository.findById(id)
                    .orElseThrow(() ->
                        new ApplicationException(
                            HttpStatus.NOT_FOUND,
                            "Application not found"));

        if (application.getType() !=
                ApplicationType.MANAGED) {

            return Map.of(
                    "available", false,
                    "message",
                    "Infrastructure metrics are only available for managed applications"
            );
        }

        if (application.getNamespace() == null ||
                application.getServiceUrl() == null) {

            return Map.of(
                    "available", false,
                    "message",
                    "Deploy the application before requesting metrics"
            );
        }

        return metricsService.getMetrics(
                application.getName(),
                application.getNamespace());
    }
}
