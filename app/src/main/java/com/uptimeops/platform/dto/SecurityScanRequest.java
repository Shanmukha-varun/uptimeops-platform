
package com.uptimeops.platform.dto;

import jakarta.validation.constraints.*;

public record SecurityScanRequest(

    @NotBlank
    @Size(max = 36)
    String requestId,

    @NotBlank
    @Size(max = 500)
    String imageTag,

    @Size(max = 50)
    String scannerVersion,

    @PositiveOrZero
    Integer criticalCount,

    @PositiveOrZero
    Integer highCount,

    @PositiveOrZero
    Integer mediumCount,

    @PositiveOrZero
    Integer lowCount,

    @PositiveOrZero
    Integer unknownCount,

    @NotBlank
    @Pattern(regexp = "PASS|WARN|FAIL|ERROR")
    String status,

    @Size(max = 2000)
    String message

) {
}
