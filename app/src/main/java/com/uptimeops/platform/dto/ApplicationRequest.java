
package com.uptimeops.platform.dto;

import com.uptimeops.platform.enums.ApplicationType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ApplicationRequest(

    @NotBlank(message = "Application name is required")
    @Size(max = 63, message = "Name cannot exceed 63 characters")
    @Pattern(
        regexp = "^[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?$",
        message = "Name must contain letters, numbers or hyphens"
    )
    String name,

    @Size(max = 500)
    String description,

    @NotNull(message = "Application type is required")
    ApplicationType type,

    @Size(max = 500)
    String repositoryUrl,

    @Size(max = 100)
    String branch,

    @Size(max = 1000)
    String healthUrl

) {
}
