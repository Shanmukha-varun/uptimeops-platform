
package com.uptimeops.platform.dto;

import com.uptimeops.platform.entity.Incident;
import com.uptimeops.platform.enums.IncidentType;
import com.uptimeops.platform.enums.IncidentStatus;
import com.uptimeops.platform.enums.IncidentSeverity;

import java.time.Instant;

public record IncidentResponse(

    Long id,
    Long applicationId,
    String applicationName,
    Long deploymentId,
    IncidentType type,
    IncidentStatus status,
    IncidentSeverity severity,
    String title,
    String description,
    String resolutionMessage,
    int failureCount,
    Instant detectedAt,
    Instant lastSeenAt,
    Instant resolvedAt,
    Instant updatedAt

) {

    public static IncidentResponse fromEntity(
            Incident incident) {

        return new IncidentResponse(

            incident.getId(),
            incident.getApplication().getId(),
            incident.getApplication().getName(),

            incident.getDeployment() == null
                    ? null
                    : incident.getDeployment().getId(),

            incident.getType(),
            incident.getStatus(),
            incident.getSeverity(),
            incident.getTitle(),
            incident.getDescription(),
            incident.getResolutionMessage(),
            incident.getFailureCount(),
            incident.getDetectedAt(),
            incident.getLastSeenAt(),
            incident.getResolvedAt(),
            incident.getUpdatedAt()
        );
    }
}
