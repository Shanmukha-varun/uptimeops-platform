
package com.uptimeops.platform.dto;

import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.enums.ApplicationStatus;

import java.time.Instant;

public record ApplicationResponse(

    Long id,
    String name,
    String description,
    ApplicationType type,
    ApplicationStatus status,
    String repositoryUrl,
    String branch,
    String healthUrl,
    String serviceUrl,
    String namespace,
    boolean monitoringEnabled,
    boolean autoRecoveryEnabled,
    Instant lastCheckedAt,
    Instant createdAt,
    Instant updatedAt

) {

    public static ApplicationResponse fromEntity(
            Application application) {

        return new ApplicationResponse(

            application.getId(),
            application.getName(),
            application.getDescription(),
            application.getType(),
            application.getStatus(),
            application.getRepositoryUrl(),
            application.getBranch(),
            application.getHealthUrl(),
            application.getServiceUrl(),
            application.getNamespace(),
            application.isMonitoringEnabled(),
            application.isAutoRecoveryEnabled(),
            application.getLastCheckedAt(),
            application.getCreatedAt(),
            application.getUpdatedAt()

        );
    }
}
