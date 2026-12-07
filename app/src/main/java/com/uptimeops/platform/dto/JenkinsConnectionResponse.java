
package com.uptimeops.platform.dto;

import java.time.Instant;

public record JenkinsConnectionResponse(

    boolean configured,

    boolean connected,

    boolean authenticated,

    String username,

    String jobName,

    boolean jobExists,

    Integer httpStatusCode,

    String message,

    Instant checkedAt

) {
}
