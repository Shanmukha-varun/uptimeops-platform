
package com.uptimeops.platform.dto;

import jakarta.validation.constraints.NotNull;

public record MonitoringRequest(

    @NotNull(message = "Monitoring enabled value is required")
    Boolean enabled

) {
}
