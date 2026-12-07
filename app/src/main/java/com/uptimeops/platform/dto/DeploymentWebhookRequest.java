
package com.uptimeops.platform.dto;

import com.uptimeops.platform.enums.DeploymentStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeploymentWebhookRequest(

    @NotBlank
    @Pattern(
        regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-"
               + "[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-"
               + "[0-9a-fA-F]{12}"
    )
    String requestId,

    @NotBlank
    @Size(max = 63)
    String appName,

    @NotBlank
    @Pattern(regexp = "[1-9][0-9]{0,17}")
    String buildId,

    @NotNull
    DeploymentStatus status,

    @Size(max = 1000)
    String buildUrl,

    @Size(max = 64)
    String commitHash,

    @Size(max = 500)
    String imageTag,

    @Size(max = 63)
    String namespace,

    @Size(max = 1000)
    String serviceUrl,

    @Size(max = 2000)
    String message,

    Boolean integrationTest

) {
}
