
package com.uptimeops.platform.dto;

public record HealthStatistics(

    Double averageResponseTimeMs,

    Long minimumResponseTimeMs,

    Long maximumResponseTimeMs

) {
}
