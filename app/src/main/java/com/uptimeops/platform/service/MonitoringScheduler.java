
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.HealthCheckResult;
import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.exception.ApplicationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(
    name = "uptimeops.monitoring.scheduler-enabled",
    havingValue = "true"
)
public class MonitoringScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    MonitoringScheduler.class);

    private final ApplicationRepository applicationRepository;
    private final HealthCheckClient healthCheckClient;
    private final HealthCheckService healthCheckService;

    public MonitoringScheduler(

            ApplicationRepository applicationRepository,
            HealthCheckClient healthCheckClient,
            HealthCheckService healthCheckService) {

        this.applicationRepository = applicationRepository;
        this.healthCheckClient = healthCheckClient;
        this.healthCheckService = healthCheckService;
    }

    @Scheduled(
        fixedDelayString =
            "${uptimeops.monitoring.interval:30000}",

        initialDelayString =
            "${uptimeops.monitoring.initial-delay:5000}"
    )
    public void monitorApplications() {

        List<Application> applications =
                applicationRepository
                        .findByMonitoringEnabledTrue();

        logger.info(
                "Monitoring cycle started. Enabled applications: {}",
                applications.size()
        );

        int recordedChecks = 0;

        for (Application application : applications) {

            // Managed monitoring will be integrated later
            if (application.getType()
                    != ApplicationType.EXTERNAL) {

                continue;
            }

            if (application.getHealthUrl() == null
                    || application.getHealthUrl().isBlank()) {

                logger.warn(
                        "Monitoring skipped for application {}: missing health URL",
                        application.getName()
                );

                continue;
            }

            try {

                HealthCheckResult result =
                        healthCheckClient.check(
                                application.getHealthUrl());

                boolean recorded =
                        healthCheckService.recordHealthCheck(

                                application.getId(),

                                application.getHealthUrl(),

                                application.getUpdatedAt(),

                                result
                        );

                if (recorded) {

                    recordedChecks++;

                    logger.info(
                        "Health check: application={}, status={}, httpCode={}, responseTime={}ms",

                        application.getName(),
                        result.status(),
                        result.httpStatusCode(),
                        result.responseTimeMs()
                    );

                } else {

                    logger.info(
                        "Health check ignored for application {}: configuration changed or result outdated",
                        application.getName()
                    );
                }

            } catch (ApplicationException exception) {

                logger.warn(
                    "Monitoring policy rejected application {}",
                    application.getName()
                );

            } catch (InterruptedException exception) {

                Thread.currentThread().interrupt();

                logger.warn("Monitoring cycle interrupted");

                return;

            } catch (Exception exception) {

                logger.error(
                    "Monitoring error for application {}",
                    application.getName(),
                    exception
                );
            }
        }

        logger.info(
                "Monitoring cycle completed. Recorded checks: {}",
                recordedChecks
        );
    }
}
