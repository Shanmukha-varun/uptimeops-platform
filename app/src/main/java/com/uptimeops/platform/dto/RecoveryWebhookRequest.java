
package com.uptimeops.platform.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;

public record RecoveryWebhookRequest(

    @NotBlank
    @Pattern(regexp =
        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-" +
        "[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-" +
        "[0-9a-fA-F]{12}")
    String eventId,

    @NotBlank
    @Size(max = 63)
    String appName,

    @NotBlank
    @Size(max = 200)
    String trigger,

    @NotBlank
    @Size(max = 100)
    String action,

    @Size(max = 2000)
    String details,

    @NotBlank
    @Size(max = 2000)
    String outcome,

    @NotBlank
    @Size(max = 63)
    String namespace,

    @NotNull
    Boolean healthVerified,

    @NotNull
    @PastOrPresent
    Instant recoveredAt

) {
}
