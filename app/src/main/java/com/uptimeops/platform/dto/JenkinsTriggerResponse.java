
package com.uptimeops.platform.dto;

import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

import java.time.Instant;

public record JenkinsTriggerResponse(

    String requestId,

    JenkinsSubmissionStatus status,

    Long queueId,

    String queueUrl,

    Integer httpStatusCode,

    String message,

    Instant submittedAt

) {
}
