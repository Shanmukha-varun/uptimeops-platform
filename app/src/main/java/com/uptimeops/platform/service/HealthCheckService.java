
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.HealthCheckResult;
import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.entity.HealthCheck;
import com.uptimeops.platform.enums.ApplicationStatus;
import com.uptimeops.platform.enums.HealthCheckStatus;
import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.repository.HealthCheckRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;

@Service
public class HealthCheckService {
    private final IncidentService incidentService;
    private final ApplicationRepository applicationRepository;
    private final HealthCheckRepository healthCheckRepository;

    public HealthCheckService(

            ApplicationRepository applicationRepository,
            HealthCheckRepository healthCheckRepository,
            IncidentService incidentService) {
        this.incidentService = incidentService;
        this.applicationRepository = applicationRepository;
        this.healthCheckRepository = healthCheckRepository;
    }

    @Transactional
    public boolean recordHealthCheck(

            Long applicationId,
            String checkedUrl,
            Instant applicationUpdatedAt,
            HealthCheckResult result) {

        Application application =
                applicationRepository
                        .findByIdForUpdate(applicationId)
                        .orElse(null);

        // Ignore results for missing or disabled applications
        if (application == null ||
                !application.isMonitoringEnabled()) {

            return false;
        }

        // Ignore results if configuration changed
        if (!Objects.equals(
                application.getHealthUrl(), checkedUrl)
                || !Objects.equals(
                application.getUpdatedAt(),
                applicationUpdatedAt)) {

            return false;
        }

        // Ignore older or duplicate results
        if (application.getLastCheckedAt() != null
                && !result.checkedAt().isAfter(
                        application.getLastCheckedAt())) {

            return false;
        }

        HealthCheck healthCheck = new HealthCheck();

        healthCheck.setApplication(application);
        healthCheck.setStatus(result.status());
        healthCheck.setHttpStatusCode(
                result.httpStatusCode());

        healthCheck.setResponseTimeMs(
                result.responseTimeMs());

        healthCheck.setMessage(result.message());
        healthCheck.setCheckedAt(result.checkedAt());

        healthCheckRepository.save(healthCheck);

        ApplicationStatus newStatus =
                result.status() == HealthCheckStatus.UP
                        ? ApplicationStatus.UP
                        : ApplicationStatus.DOWN;

        application.setStatus(newStatus);

        application.setLastCheckedAt(
                result.checkedAt());

        applicationRepository.save(application);
        incidentService.processHealthCheck(application, result);
        return true;
    }
}
