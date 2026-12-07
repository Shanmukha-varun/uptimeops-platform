
package com.uptimeops.platform.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DeploymentRequest(

    @NotNull(message = "Application ID is required")
    @Positive(message = "Application ID must be positive")
    Long applicationId

) {
}
