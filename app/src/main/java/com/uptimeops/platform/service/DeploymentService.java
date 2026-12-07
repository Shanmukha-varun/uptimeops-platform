
package com.uptimeops.platform.service;

import com.uptimeops.platform.config.ApplicationPolicy;

import com.uptimeops.platform.dto.DeploymentRequest;
import com.uptimeops.platform.dto.DeploymentResponse;

import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.entity.Deployment;

import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.enums.DeploymentStatus;

import com.uptimeops.platform.exception.ApplicationException;

import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.repository.DeploymentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class DeploymentService {

    private static final Set<DeploymentStatus> ACTIVE_STATUSES =
            Set.of(
                    DeploymentStatus.QUEUED,
                    DeploymentStatus.BUILDING,
                    DeploymentStatus.TESTING,
                    DeploymentStatus.SCANNING,
                    DeploymentStatus.DEPLOYING,
                    DeploymentStatus.VERIFYING
            );

    private final ApplicationRepository applicationRepository;

    private final DeploymentRepository deploymentRepository;

    private final ApplicationPolicy applicationPolicy;

    public DeploymentService(

            ApplicationRepository applicationRepository,

            DeploymentRepository deploymentRepository,

            ApplicationPolicy applicationPolicy) {

        this.applicationRepository = applicationRepository;
        this.deploymentRepository = deploymentRepository;
        this.applicationPolicy = applicationPolicy;
    }

    // Create a new deployment request
    @Transactional
    public DeploymentResponse createDeployment(
            DeploymentRequest request) {

        Application application =
                applicationRepository
                        .findByIdForUpdate(
                                request.applicationId())
                        .orElseThrow(() ->
                                new ApplicationException(
                                    HttpStatus.NOT_FOUND,
                                    "Application not found"
                                ));

        // Only managed applications can be deployed
        if (application.getType()
                != ApplicationType.MANAGED) {

            throw new ApplicationException(

                    HttpStatus.BAD_REQUEST,

                    "Only managed applications can be deployed"
            );
        }

        // Revalidate repository and branch
        applicationPolicy.validateRepository(

                application.getRepositoryUrl(),

                application.getBranch()
        );

        // Prevent concurrent deployments
        boolean activeDeploymentExists =
                deploymentRepository
                    .existsByApplicationIdAndStatusIn(

                            application.getId(),

                            ACTIVE_STATUSES
                    );

        if (activeDeploymentExists) {

            throw new ApplicationException(

                    HttpStatus.CONFLICT,

                    "An active deployment already exists for this application"
            );
        }

        Deployment deployment = new Deployment();

        deployment.setApplication(application);

        deployment.setRepositoryUrl(
                application.getRepositoryUrl());

        deployment.setBranch(
                application.getBranch());

        deployment.setStatus(
                DeploymentStatus.QUEUED);

        deployment.setMessage(
                "Deployment request created. Awaiting Jenkins submission."
        );

        Deployment savedDeployment =
                deploymentRepository.saveAndFlush(deployment);

        return DeploymentResponse.fromEntity(
                savedDeployment);
    }

    // Retrieve the latest 50 deployments
    @Transactional(readOnly = true)
    public List<DeploymentResponse> getAllDeployments() {

        return deploymentRepository
                .findTop50ByOrderByCreatedAtDesc()
                .stream()
                .map(DeploymentResponse::fromEntity)
                .toList();
    }

    // Retrieve a deployment using its database ID
    @Transactional(readOnly = true)
    public DeploymentResponse getDeploymentById(Long id) {

        Deployment deployment =
                deploymentRepository.findById(id)
                        .orElseThrow(() ->
                                new ApplicationException(
                                    HttpStatus.NOT_FOUND,
                                    "Deployment not found"
                                ));

        return DeploymentResponse.fromEntity(deployment);
    }

    // Retrieve a deployment using its unique request ID
    @Transactional(readOnly = true)
    public DeploymentResponse getDeploymentByRequestId(
            String requestId) {

        Deployment deployment =
                deploymentRepository.findByRequestId(requestId)
                        .orElseThrow(() ->
                                new ApplicationException(
                                    HttpStatus.NOT_FOUND,
                                    "Deployment request not found"
                                ));

        return DeploymentResponse.fromEntity(deployment);
    }

    // Retrieve deployment history of an application
    @Transactional(readOnly = true)
    public List<DeploymentResponse>
            getApplicationDeployments(Long applicationId) {

        if (!applicationRepository.existsById(applicationId)) {

            throw new ApplicationException(
                    HttpStatus.NOT_FOUND,
                    "Application not found"
            );
        }

        return deploymentRepository
                .findTop50ByApplicationIdOrderByCreatedAtDesc(
                        applicationId)
                .stream()
                .map(DeploymentResponse::fromEntity)
                .toList();
    }
}
