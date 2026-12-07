
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.DeploymentResponse;
import com.uptimeops.platform.dto.JenkinsTriggerResponse;

import com.uptimeops.platform.entity.Deployment;

import com.uptimeops.platform.enums.DeploymentStatus;
import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

import com.uptimeops.platform.exception.ApplicationException;
import com.uptimeops.platform.repository.DeploymentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.Instant;
import java.util.Optional;

@Service
public class DeploymentSubmissionStateService {

    private final DeploymentRepository deploymentRepository;

    public DeploymentSubmissionStateService(
            DeploymentRepository deploymentRepository) {

        this.deploymentRepository = deploymentRepository;
    }

    // Reserve a deployment for Jenkins submission

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<DeploymentResponse> claimSubmission(
            Long deploymentId) {

        Deployment deployment = deploymentRepository

                .findByIdForUpdate(deploymentId)

                .orElseThrow(() -> new ApplicationException(
                        HttpStatus.NOT_FOUND,
                        "Deployment not found"
                ));

        // Submit only queued deployments

        if (deployment.getStatus()
                != DeploymentStatus.QUEUED) {

            return Optional.empty();
        }

        // Prevent duplicate Jenkins submissions

        if (deployment.getSubmissionStatus()
                != JenkinsSubmissionStatus.PENDING) {

            return Optional.empty();
        }

        deployment.setSubmissionStatus(
                JenkinsSubmissionStatus.SUBMITTING
        );

        deployment.setSubmittedAt(
                Instant.now()
        );

        deployment.setMessage(
                "Submitting deployment request to Jenkins"
        );

        Deployment savedDeployment =
                deploymentRepository.saveAndFlush(deployment);

        return Optional.of(
                DeploymentResponse.fromEntity(savedDeployment)
        );
    }

    // Persist the outcome returned by Jenkins

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public DeploymentResponse completeSubmission(
            Long deploymentId,
            JenkinsTriggerResponse response) {

        Deployment deployment = deploymentRepository

                .findByIdForUpdate(deploymentId)

                .orElseThrow(() -> new ApplicationException(
                        HttpStatus.NOT_FOUND,
                        "Deployment not found"
                ));

        // Ensure the response belongs to this deployment

        if (response == null ||
                !deployment.getRequestId()
                        .equals(response.requestId())) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Jenkins response request ID mismatch"
            );
        }

        // Prevent overwriting an already processed result

        if (deployment.getSubmissionStatus()
                != JenkinsSubmissionStatus.SUBMITTING) {

            return DeploymentResponse.fromEntity(deployment);
        }

        JenkinsSubmissionStatus outcome = response.status();

        if (outcome != JenkinsSubmissionStatus.ACCEPTED
                && outcome != JenkinsSubmissionStatus.REJECTED
                && outcome != JenkinsSubmissionStatus.UNKNOWN) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Jenkins submission outcome"
            );
        }

        deployment.setSubmissionStatus(outcome);

        deployment.setQueueId(
                response.queueId()
        );

        deployment.setQueueUrl(
                response.queueUrl()
        );

        deployment.setSubmissionHttpCode(
                response.httpStatusCode()
        );

        deployment.setMessage(
                response.message()
        );

        switch (outcome) {

            case ACCEPTED -> {

                // Jenkins accepted the request.
                // Actual deployment is not yet completed.

            }

            case REJECTED -> {

                if (deployment.getStatus()
                        == DeploymentStatus.QUEUED) {

                    deployment.setStatus(
                            DeploymentStatus.FAILED
                    );

                    deployment.setCompletedAt(
                            Instant.now()
                    );
                }
            }

            case UNKNOWN -> {

                deployment.setMessage(
                        "Jenkins submission outcome is uncertain. "
                        + "Manual verification required. "
                        + "Do not retry automatically."
                );
            }

            default -> throw new IllegalStateException(
                    "Unexpected submission status"
            );
        }

        Deployment savedDeployment =
                deploymentRepository.saveAndFlush(deployment);

        return DeploymentResponse.fromEntity(savedDeployment);
    }
}
