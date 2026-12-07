
package com.uptimeops.platform.service;

import com.uptimeops.platform.enums.*;
import com.uptimeops.platform.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class DashboardService {

    private final ApplicationRepository applicationRepository;
    private final DeploymentRepository deploymentRepository;
    private final IncidentRepository incidentRepository;
    private final RecoveryRecordRepository recoveryRepository;
    private final SecurityScanRepository scanRepository;

    public DashboardService(
            ApplicationRepository applicationRepository,
            DeploymentRepository deploymentRepository,
            IncidentRepository incidentRepository,
            RecoveryRecordRepository recoveryRepository,
            SecurityScanRepository scanRepository) {

        this.applicationRepository = applicationRepository;
        this.deploymentRepository = deploymentRepository;
        this.incidentRepository = incidentRepository;
        this.recoveryRepository = recoveryRepository;
        this.scanRepository = scanRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardSummary() {

        Map<String, Object> dashboard =
                new LinkedHashMap<>();

        Map<String, Long> applications =
                new LinkedHashMap<>();

        applications.put(
            "total", applicationRepository.countByArchivedAtIsNull()
        );

        for (ApplicationStatus status :
                ApplicationStatus.values()) {

            applications.put(
                status.name().toLowerCase(
                    java.util.Locale.ROOT
                ),
                applicationRepository.countByStatusAndArchivedAtIsNull(status)
            );
        }

        applications.put(
            "managed",
            applicationRepository.countByTypeAndArchivedAtIsNull(
                ApplicationType.MANAGED
            )
        );

        applications.put(
            "external",
            applicationRepository.countByType(
                ApplicationType.EXTERNAL
            )
        );

        dashboard.put("applications", applications);

        Map<String, Long> deployments =
                new LinkedHashMap<>();

        deployments.put(
            "total", deploymentRepository.count()
        );

        for (DeploymentStatus status :
                DeploymentStatus.values()) {

            deployments.put(
                status.name().toLowerCase(
                    java.util.Locale.ROOT
                ),
                deploymentRepository.countByStatus(status)
            );
        }

        dashboard.put("deployments", deployments);

        Map<String, Long> incidents =
                new LinkedHashMap<>();

        incidents.put(
            "total", incidentRepository.count()
        );

        for (IncidentStatus status :
                IncidentStatus.values()) {

            incidents.put(
                status.name().toLowerCase(
                    java.util.Locale.ROOT
                ),
                incidentRepository.countByStatus(status)
            );
        }

        dashboard.put("incidents", incidents);

        Map<String, Long> recoveries =
                new LinkedHashMap<>();

        recoveries.put(
            "total", recoveryRepository.count()
        );

        for (RecoveryStatus status :
                RecoveryStatus.values()) {

            recoveries.put(
                status.name().toLowerCase(
                    java.util.Locale.ROOT
                ),
                recoveryRepository.countByStatus(status)
            );
        }

        dashboard.put("recoveries", recoveries);

        Map<String, Long> security =
                new LinkedHashMap<>();

        security.put(
            "total", scanRepository.count()
        );

        for (SecurityScanStatus status :
                SecurityScanStatus.values()) {

            security.put(
                status.name().toLowerCase(
                    java.util.Locale.ROOT
                ),
                scanRepository.countByStatus(status)
            );
        }

        dashboard.put("security", security);

        return dashboard;
    }
}
