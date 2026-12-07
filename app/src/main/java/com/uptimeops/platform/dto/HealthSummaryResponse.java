
package com.uptimeops.platform.dto;

import com.uptimeops.platform.enums.ApplicationStatus;

import java.time.Instant;

public record HealthSummaryResponse(

    Long applicationId,

    String applicationName,

    ApplicationStatus currentStatus,

    boolean monitoringEnabled,

    long totalChecks,

    long successfulChecks,

    long failedChecks,

    Double availabilityPercentage,

    Double averageResponseTimeMs,

    Long minimumResponseTimeMs,

    Long maximumResponseTimeMs,

    Long latestResponseTimeMs,

    Instant lastCheckedAt,

    Instant periodStart,

    Instant periodEnd

) {
}
