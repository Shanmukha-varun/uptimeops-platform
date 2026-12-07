
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.DeploymentResponse;
import com.uptimeops.platform.dto.JenkinsTriggerResponse;

import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class DeploymentSubmissionService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    DeploymentSubmissionService.class
            );

    private final DeploymentSubmissionStateService stateService;

    private final JenkinsClient jenkinsClient;

    private final DeploymentService deploymentService;

    public DeploymentSubmissionService(
            DeploymentSubmissionStateService stateService,
            JenkinsClient jenkinsClient,
            DeploymentService deploymentService) {

        this.stateService = stateService;
        this.jenkinsClient = jenkinsClient;
        this.deploymentService = deploymentService;
    }

    @Transactional(propagation = Propagation.NEVER)
    public DeploymentResponse submitDeployment(
            Long deploymentId) {

        // Step 1: Claim the deployment in MySQL

        Optional<DeploymentResponse> claimedDeployment =
                stateService.claimSubmission(deploymentId);

        // Prevent duplicate submissions

        if (claimedDeployment.isEmpty()) {

            logger.info(
                    "Skipping submission for deployment {}",
                    deploymentId
            );

            return deploymentService
                    .getDeploymentById(deploymentId);
        }

        DeploymentResponse deployment =
                claimedDeployment.get();

        logger.info(
                "Submitting deployment {} with request ID {}",
                deployment.id(),
                deployment.requestId()
        );

        // Step 2: Communicate with Jenkins

        JenkinsTriggerResponse triggerResponse;

        try {

            triggerResponse = jenkinsClient.triggerBuild(

                    deployment.requestId(),

                    deployment.repositoryUrl(),

                    deployment.branch(),

                    deployment.applicationName()
            );

        } catch (RuntimeException exception) {

            logger.error(
                    "Unexpected Jenkins submission error "
                    + "for deployment {}. Exception type: {}",
                    deploymentId,
                    exception.getClass().getSimpleName()
            );

            triggerResponse = new JenkinsTriggerResponse(

                    deployment.requestId(),

                    JenkinsSubmissionStatus.UNKNOWN,

                    null,

                    null,

                    null,

                    "Unexpected submission error. "
                    + "Manual verification required.",

                    Instant.now()
            );
        }

        // Step 3: Persist Jenkins submission result

        DeploymentResponse updatedDeployment =
                stateService.completeSubmission(

                        deploymentId,

                        triggerResponse
                );

        logger.info(
                "Deployment {} submission completed. "
                + "Status: {}, Queue ID: {}",

                deploymentId,

                updatedDeployment.submissionStatus(),

                updatedDeployment.queueId()
        );

        return updatedDeployment;
    }
}
