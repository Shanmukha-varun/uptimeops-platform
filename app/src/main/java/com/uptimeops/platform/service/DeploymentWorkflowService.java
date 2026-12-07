
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.DeploymentRequest;
import com.uptimeops.platform.dto.DeploymentResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeploymentWorkflowService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    DeploymentWorkflowService.class
            );

    private final DeploymentService deploymentService;

    private final DeploymentSubmissionService submissionService;

    public DeploymentWorkflowService(
            DeploymentService deploymentService,
            DeploymentSubmissionService submissionService) {

        this.deploymentService = deploymentService;
        this.submissionService = submissionService;
    }

    @Transactional(propagation = Propagation.NEVER)
    public DeploymentResponse deployApplication(
            DeploymentRequest request) {

        // Step 1: Validate and create deployment record

        DeploymentResponse deployment =
                deploymentService.createDeployment(request);

        logger.info(
                "Deployment created: ID={}, Request ID={}, Application={}",
                deployment.id(),
                deployment.requestId(),
                deployment.applicationName()
        );

        // Step 2: Submit the committed deployment to Jenkins

        DeploymentResponse submittedDeployment =
                submissionService.submitDeployment(
                        deployment.id()
                );

        logger.info(
                "Deployment workflow completed: ID={}, Submission status={}",
                submittedDeployment.id(),
                submittedDeployment.submissionStatus()
        );

        // Step 3: Return the updated deployment information

        return submittedDeployment;
    }
}
