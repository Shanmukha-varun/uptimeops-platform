
package com.uptimeops.platform.dto;

import com.uptimeops.platform.enums.HealthCheckStatus;

import java.time.Instant;

public record HealthCheckResult(

    HealthCheckStatus status,
    Integer httpStatusCode,
    Long responseTimeMs,
    String message,
    Instant checkedAt

) {
}
