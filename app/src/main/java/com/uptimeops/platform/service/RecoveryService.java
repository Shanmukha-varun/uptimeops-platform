
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.*;
import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.entity.Incident;
import com.uptimeops.platform.entity.RecoveryRecord;
import com.uptimeops.platform.enums.*;
import com.uptimeops.platform.exception.ApplicationException;
import com.uptimeops.platform.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.Locale;

@Service
public class RecoveryService {

    private final ApplicationRepository applicationRepository;
    private final IncidentRepository incidentRepository;
    private final RecoveryRecordRepository recoveryRepository;

    private static final Set<IncidentStatus> ACTIVE =
        Set.of(
            IncidentStatus.OPEN,
            IncidentStatus.RECOVERING,
            IncidentStatus.RECOVERY_FAILED
        );

    public RecoveryService(
            ApplicationRepository applicationRepository,
            IncidentRepository incidentRepository,
            RecoveryRecordRepository recoveryRepository) {

        this.applicationRepository = applicationRepository;
        this.incidentRepository = incidentRepository;
        this.recoveryRepository = recoveryRepository;
    }

    @Transactional
    public RecoveryResponse processRecovery(
            RecoveryWebhookRequest request) {

        Application found = applicationRepository
            .findByName(request.appName())
            .orElseThrow(() -> new ApplicationException(
                HttpStatus.NOT_FOUND,
                "Application not found"
            ));

        Application application = applicationRepository
            .findByIdForUpdate(found.getId())
            .orElseThrow(() -> new ApplicationException(
                HttpStatus.NOT_FOUND,
                "Application not found"
            ));

        if (application.getType() != ApplicationType.MANAGED) {
            throw new ApplicationException(
                HttpStatus.BAD_REQUEST,
                "Recovery events require a managed application"
            );
        }

        RecoveryRecord existing = recoveryRepository
            .findByEventId(request.eventId())
            .orElse(null);

        if (existing != null) {

            if (!existing.getIncident().getApplication()
                    .getId().equals(application.getId())) {

                throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Recovery event ID mismatch"
                );
            }

            return RecoveryResponse.fromEntity(existing);
        }

        IncidentType type = identifyType(request.trigger());

        RecoveryAction action = identifyAction(request.action());

        boolean verified =
            Boolean.TRUE.equals(request.healthVerified())
            && "verified_healthy".equalsIgnoreCase(
                request.outcome()
            );

        Incident incident = incidentRepository
            .findFirstByApplicationIdAndTypeAndStatusInOrderByDetectedAtDesc(
                application.getId(),
                type,
                ACTIVE
            )
            .orElse(null);

        if (incident != null &&
                request.recoveredAt().isBefore(
                    incident.getLastSeenAt())) {

            throw new ApplicationException(
                HttpStatus.CONFLICT,
                "Recovery event is older than the incident"
            );
        }

        if (incident == null) {

            incident = new Incident();

            incident.setApplication(application);
            incident.setType(type);
            incident.setSeverity(IncidentSeverity.HIGH);

            incident.setTitle(
                application.getName() + ": " + type.name()
            );

            incident.setDetectedAt(request.recoveredAt());
            incident.setFailureCount(1);

        } else {

            incident.setFailureCount(
                incident.getFailureCount() + 1
            );
        }

        incident.setDescription(request.trigger());
        incident.setLastSeenAt(request.recoveredAt());

        incident.setStatus(
            verified
                ? IncidentStatus.RESOLVED
                : IncidentStatus.RECOVERY_FAILED
        );

        if (verified) {
            incident.setResolvedAt(request.recoveredAt());
        }

        incident.setResolutionMessage(request.outcome());

        incident = incidentRepository.saveAndFlush(incident);

        int attemptNumber = recoveryRepository
            .findFirstByIncidentIdOrderByAttemptNumberDesc(
                incident.getId()
            )
            .map(record -> record.getAttemptNumber() + 1)
            .orElse(1);

        RecoveryRecord recovery = new RecoveryRecord();

        recovery.setEventId(request.eventId());
        recovery.setIncident(incident);
        recovery.setAction(action);

        recovery.setStatus(
            verified
                ? RecoveryStatus.SUCCESS
                : RecoveryStatus.FAILED
        );

        recovery.setAttemptNumber(attemptNumber);
        recovery.setTriggerSource("KUBERNETES_RECOVERY_ENGINE");
        recovery.setNamespace(request.namespace());
        recovery.setResourceName(request.appName());
        recovery.setDetails(request.details());
        recovery.setOutcome(request.outcome());
        recovery.setHealthVerified(verified);
        recovery.setCompletedAt(request.recoveredAt());

        return RecoveryResponse.fromEntity(
            recoveryRepository.saveAndFlush(recovery)
        );
    }

    private IncidentType identifyType(String trigger) {

        String value = trigger.toLowerCase(Locale.ROOT);

        if (value.contains("crashloop")) {
            return IncidentType.CRASH_LOOP_BACKOFF;
        }

        if (value.contains("imagepull")) {
            return IncidentType.IMAGE_PULL_BACKOFF;
        }

        if (value.contains("oom")) {
            return IncidentType.OOM_KILLED;
        }

        return IncidentType.POD_UNAVAILABLE;
    }

    private RecoveryAction identifyAction(String action) {

        String value = action.toLowerCase(Locale.ROOT);

        if (value.contains("rollback") ||
                value.contains("rollout undo")) {

            return RecoveryAction.ROLLBACK_DEPLOYMENT;
        }

        if (value.equals("pod_restart") ||
                value.equals("restart_pod")) {

            return RecoveryAction.RESTART_POD;
        }

        if (value.equals("kubernetes_self_healing")) {
            return RecoveryAction.KUBERNETES_SELF_HEALING;
        }

        throw new ApplicationException(
            HttpStatus.BAD_REQUEST,
            "Unsupported recovery action"
        );
    }

    @Transactional(readOnly = true)
    public List<RecoveryResponse> getAllRecoveries() {

        return recoveryRepository
            .findTop50ByOrderByCreatedAtDesc()
            .stream()
            .map(RecoveryResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<RecoveryResponse> getIncidentRecoveries(Long id) {

        if (!incidentRepository.existsById(id)) {

            throw new ApplicationException(
                HttpStatus.NOT_FOUND,
                "Incident not found"
            );
        }

        return recoveryRepository
            .findByIncidentIdOrderByAttemptNumberAsc(id)
            .stream()
            .map(RecoveryResponse::fromEntity)
            .toList();
    }
}
