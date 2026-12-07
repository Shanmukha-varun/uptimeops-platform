
package com.uptimeops.platform.dto;

import com.uptimeops.platform.entity.RecoveryRecord;
import com.uptimeops.platform.enums.RecoveryAction;
import com.uptimeops.platform.enums.RecoveryStatus;

import java.time.Instant;

public record RecoveryResponse(

    Long id,
    String recoveryId,
    String eventId,
    Long incidentId,
    String applicationName,
    RecoveryAction action,
    RecoveryStatus status,
    int attemptNumber,
    String namespace,
    String details,
    String outcome,
    boolean healthVerified,
    Instant createdAt,
    Instant completedAt

) {

    public static RecoveryResponse fromEntity(
            RecoveryRecord record) {

        return new RecoveryResponse(
            record.getId(),
            record.getRecoveryId(),
            record.getEventId(),
            record.getIncident().getId(),
            record.getIncident().getApplication().getName(),
            record.getAction(),
            record.getStatus(),
            record.getAttemptNumber(),
            record.getNamespace(),
            record.getDetails(),
            record.getOutcome(),
            record.isHealthVerified(),
            record.getCreatedAt(),
            record.getCompletedAt()
        );
    }
}
