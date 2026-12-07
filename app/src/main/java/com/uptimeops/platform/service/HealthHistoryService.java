
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.AvailabilityResponse;
import com.uptimeops.platform.dto.HealthCheckResponse;
import com.uptimeops.platform.dto.HealthStatistics;
import com.uptimeops.platform.dto.HealthSummaryResponse;

import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.entity.HealthCheck;

import com.uptimeops.platform.enums.HealthCheckStatus;

import com.uptimeops.platform.exception.ApplicationException;

import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.repository.HealthCheckRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class HealthHistoryService {

    private final ApplicationRepository applicationRepository;
    private final HealthCheckRepository healthCheckRepository;

    public HealthHistoryService(

            ApplicationRepository applicationRepository,
            HealthCheckRepository healthCheckRepository) {

        this.applicationRepository = applicationRepository;
        this.healthCheckRepository = healthCheckRepository;
    }

    // Retrieve the latest 50 health checks
    public List<HealthCheckResponse> getHealthChecks(
            Long applicationId) {

        findApplication(applicationId);

        return healthCheckRepository
                .findTop50ByApplicationIdOrderByCheckedAtDesc(
                        applicationId)
                .stream()
                .map(HealthCheckResponse::fromEntity)
                .toList();
    }

    // Calculate sampled availability
    public AvailabilityResponse getAvailability(

            Long applicationId,
            int hours) {

        Application application =
                findApplication(applicationId);

        validateHours(hours);

        Instant periodEnd = Instant.now();

        Instant periodStart =
                periodEnd.minus(hours, ChronoUnit.HOURS);

        return calculateAvailability(
                application,
                periodStart,
                periodEnd
        );
    }

    // Calculate complete application health summary
    public HealthSummaryResponse getHealthSummary(

            Long applicationId,
            int hours) {

        Application application =
                findApplication(applicationId);

        validateHours(hours);

        Instant periodEnd = Instant.now();

        Instant periodStart =
                periodEnd.minus(hours, ChronoUnit.HOURS);

        AvailabilityResponse availability =
                calculateAvailability(
                        application,
                        periodStart,
                        periodEnd
                );

        HealthStatistics statistics =
                healthCheckRepository
                        .calculateResponseTimeStatistics(

                                applicationId,

                                HealthCheckStatus.UP,

                                periodStart,

                                periodEnd
                        );

        Long latestResponseTime =
                healthCheckRepository
                        .findFirstByApplicationIdAndCheckedAtBetweenOrderByCheckedAtDesc(

                                applicationId,
                                periodStart,
                                periodEnd

                        )
                        .map(HealthCheck::getResponseTimeMs)
                        .orElse(null);

        return new HealthSummaryResponse(

                application.getId(),

                application.getName(),

                application.getStatus(),

                application.isMonitoringEnabled(),

                availability.totalChecks(),

                availability.successfulChecks(),

                availability.failedChecks(),

                availability.availabilityPercentage(),

                roundToTwoDecimals(
                    statistics.averageResponseTimeMs()),

                statistics.minimumResponseTimeMs(),

                statistics.maximumResponseTimeMs(),

                latestResponseTime,

                application.getLastCheckedAt(),

                periodStart,

                periodEnd
        );
    }

    // Shared availability calculation
    private AvailabilityResponse calculateAvailability(

            Application application,
            Instant periodStart,
            Instant periodEnd) {

        long totalChecks =
                healthCheckRepository
                        .countByApplicationIdAndCheckedAtBetween(

                                application.getId(),
                                periodStart,
                                periodEnd
                        );

        long successfulChecks =
                healthCheckRepository
                    .countByApplicationIdAndStatusAndCheckedAtBetween(

                            application.getId(),
                            HealthCheckStatus.UP,
                            periodStart,
                            periodEnd
                    );

        long failedChecks =
                totalChecks - successfulChecks;

        Double availabilityPercentage =
                totalChecks == 0

                    ? null

                    : roundToTwoDecimals(
                        successfulChecks * 100.0
                                / totalChecks
                    );

        return new AvailabilityResponse(

                application.getId(),

                application.getName(),

                totalChecks,

                successfulChecks,

                failedChecks,

                availabilityPercentage,

                periodStart,

                periodEnd
        );
    }

    // Validate that the application exists
    private Application findApplication(Long id) {

        return applicationRepository.findById(id)
                .orElseThrow(() ->
                        new ApplicationException(
                                HttpStatus.NOT_FOUND,
                                "Application not found"
                        ));
    }

    // Restrict the statistics time window
    private void validateHours(int hours) {

        if (hours < 1 || hours > 720) {

            throw new ApplicationException(

                    HttpStatus.BAD_REQUEST,

                    "Hours must be between 1 and 720"
            );
        }
    }

    // Round decimal statistics
    private Double roundToTwoDecimals(Double value) {

        if (value == null) {
            return null;
        }

        return Math.round(value * 100.0) / 100.0;
    }
}
