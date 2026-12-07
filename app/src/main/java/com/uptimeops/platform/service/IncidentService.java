
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.IncidentResponse;
import com.uptimeops.platform.dto.HealthCheckResult;

import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.entity.Incident;

import com.uptimeops.platform.enums.*;

import com.uptimeops.platform.exception.ApplicationException;

import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.repository.IncidentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;

    private final ApplicationRepository applicationRepository;

    private static final Set<IncidentStatus> ACTIVE_STATUSES =
            Set.of(
                IncidentStatus.OPEN,
                IncidentStatus.RECOVERING,
                IncidentStatus.RECOVERY_FAILED
            );

    public IncidentService(
            IncidentRepository incidentRepository,
            ApplicationRepository applicationRepository) {

        this.incidentRepository = incidentRepository;
        this.applicationRepository = applicationRepository;
    }

    @Transactional
    public void processHealthCheck(
            Application application,
            HealthCheckResult result) {

        if (result.status() == HealthCheckStatus.DOWN) {

            registerHealthFailure(application, result);

        } else if (result.status() == HealthCheckStatus.UP) {

            resolveHealthIncidents(application, result);
        }
    }

    private void registerHealthFailure(
            Application application,
            HealthCheckResult result) {

        Incident incident = incidentRepository

            .findFirstByApplicationIdAndTypeAndStatusInOrderByDetectedAtDesc(

                application.getId(),

                IncidentType.HEALTH_CHECK_FAILED,

                ACTIVE_STATUSES
            )

            .orElse(null);

        if (incident == null) {

            incident = new Incident();

            incident.setApplication(application);

            incident.setType(
                    IncidentType.HEALTH_CHECK_FAILED
            );

            incident.setStatus(
                    IncidentStatus.OPEN
            );

            incident.setSeverity(
                    IncidentSeverity.HIGH
            );

            incident.setTitle(
                    application.getName()
                    + " is unavailable"
            );

            incident.setFailureCount(1);

            incident.setDetectedAt(
                    result.checkedAt()
            );

        } else {

            incident.setFailureCount(
                    incident.getFailureCount() + 1
            );
        }

        incident.setDescription(
                result.message()
        );

        incident.setLastSeenAt(
                result.checkedAt()
        );

        incidentRepository.save(incident);
    }

    private void resolveHealthIncidents(
            Application application,
            HealthCheckResult result) {

        List<Incident> activeIncidents =
                incidentRepository
                    .findByApplicationIdAndStatusIn(
                        application.getId(),
                        ACTIVE_STATUSES
                    );

        for (Incident incident : activeIncidents) {

            if (incident.getType()
                    != IncidentType.HEALTH_CHECK_FAILED) {

                continue;
            }

            incident.setStatus(
                    IncidentStatus.RESOLVED
            );

            incident.setResolvedAt(
                    result.checkedAt()
            );

            incident.setResolutionMessage(
                    "Application health check returned UP"
            );

            incidentRepository.save(incident);
        }
    }

    @Transactional(readOnly = true)
    public List<IncidentResponse> getAllIncidents() {

        return incidentRepository

                .findTop50ByOrderByDetectedAtDesc()

                .stream()

                .map(IncidentResponse::fromEntity)

                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentResponse getIncidentById(Long id) {

        Incident incident = incidentRepository

                .findById(id)

                .orElseThrow(() ->
                    new ApplicationException(
                        HttpStatus.NOT_FOUND,
                        "Incident not found"
                    )
                );

        return IncidentResponse.fromEntity(incident);
    }

    @Transactional(readOnly = true)
    public List<IncidentResponse> getApplicationIncidents(
            Long applicationId) {

        if (!applicationRepository.existsById(applicationId)) {

            throw new ApplicationException(
                    HttpStatus.NOT_FOUND,
                    "Application not found"
            );
        }

        return incidentRepository

                .findTop50ByApplicationIdOrderByDetectedAtDesc(
                    applicationId
                )

                .stream()

                .map(IncidentResponse::fromEntity)

                .toList();
    }
}
