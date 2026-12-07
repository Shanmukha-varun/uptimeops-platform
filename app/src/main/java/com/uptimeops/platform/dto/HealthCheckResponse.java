
package com.uptimeops.platform.dto;

import com.uptimeops.platform.entity.HealthCheck;
import com.uptimeops.platform.enums.HealthCheckStatus;

import java.time.Instant;

public record HealthCheckResponse(

    Long id,
    Long applicationId,
    HealthCheckStatus status,
    Integer httpStatusCode,
    Long responseTimeMs,
    String message,
    Instant checkedAt

) {

    public static HealthCheckResponse fromEntity(
            HealthCheck healthCheck) {

        return new HealthCheckResponse(

            healthCheck.getId(),

            healthCheck.getApplication().getId(),

            healthCheck.getStatus(),

            healthCheck.getHttpStatusCode(),

            healthCheck.getResponseTimeMs(),

            healthCheck.getMessage(),

            healthCheck.getCheckedAt()

        );
    }
}
