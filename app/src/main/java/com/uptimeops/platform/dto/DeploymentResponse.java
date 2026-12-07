
package com.uptimeops.platform.dto;

import com.uptimeops.platform.entity.Deployment;

import com.uptimeops.platform.enums.DeploymentStatus;
import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

import java.time.Instant;

public record DeploymentResponse(

    Long id,

    String requestId,

    Long applicationId,

    String applicationName,

    DeploymentStatus status,

    JenkinsSubmissionStatus submissionStatus,

    String repositoryUrl,

    String branch,

    String commitHash,

    Long queueId,

    String queueUrl,

    Integer submissionHttpCode,

    Instant submittedAt,

    String buildId,

    String buildUrl,

    String imageTag,

    String namespace,

    String serviceUrl,

    String message,

    Instant createdAt,

    Instant startedAt,

    Instant completedAt,

    Instant updatedAt

) {

    public static DeploymentResponse fromEntity(
            Deployment deployment) {

        return new DeploymentResponse(

            deployment.getId(),

            deployment.getRequestId(),

            deployment.getApplication().getId(),

            deployment.getApplication().getName(),

            deployment.getStatus(),

            deployment.getSubmissionStatus(),

            deployment.getRepositoryUrl(),

            deployment.getBranch(),

            deployment.getCommitHash(),

            deployment.getQueueId(),

            deployment.getQueueUrl(),

            deployment.getSubmissionHttpCode(),

            deployment.getSubmittedAt(),

            deployment.getBuildId(),

            deployment.getBuildUrl(),

            deployment.getImageTag(),

            deployment.getNamespace(),

            deployment.getServiceUrl(),

            deployment.getMessage(),

            deployment.getCreatedAt(),

            deployment.getStartedAt(),

            deployment.getCompletedAt(),

            deployment.getUpdatedAt()

        );
    }
}
