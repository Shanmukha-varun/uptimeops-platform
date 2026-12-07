
package com.uptimeops.platform.dto;

import java.time.Instant;

public record AvailabilityResponse(

    Long applicationId,
    String applicationName,

    long totalChecks,
    long successfulChecks,
    long failedChecks,

    Double availabilityPercentage,

    Instant periodStart,
    Instant periodEnd

) {
}
