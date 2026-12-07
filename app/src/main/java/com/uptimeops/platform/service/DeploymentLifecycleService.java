
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.DeploymentResponse;
import com.uptimeops.platform.dto.DeploymentWebhookRequest;

import com.uptimeops.platform.entity.Deployment;
import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.enums.ApplicationStatus;
import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.repository.ApplicationRepository;
import com.uptimeops.platform.entity.SecurityScan;
import com.uptimeops.platform.enums.SecurityScanStatus;
import com.uptimeops.platform.repository.SecurityScanRepository;

import com.uptimeops.platform.enums.DeploymentStatus;
import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

import com.uptimeops.platform.exception.ApplicationException;
import com.uptimeops.platform.repository.DeploymentRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
public class DeploymentLifecycleService {

    private final DeploymentRepository deploymentRepository;

    private final ApplicationRepository applicationRepository;

    private final SecurityScanRepository securityScanRepository;

    private static final Set<DeploymentStatus> TERMINAL_STATUSES =
            Set.of(
                    DeploymentStatus.SUCCESS,
                    DeploymentStatus.FAILED,
                    DeploymentStatus.CANCELLED,
                    DeploymentStatus.TEST_COMPLETED
            );

    public DeploymentLifecycleService(
            DeploymentRepository deploymentRepository,
            SecurityScanRepository securityScanRepository,
            ApplicationRepository applicationRepository) {

        this.deploymentRepository = deploymentRepository;
        this.securityScanRepository = securityScanRepository;
        this.applicationRepository = applicationRepository;
    }

    @Transactional
    public DeploymentResponse processWebhook(
            DeploymentWebhookRequest request) {

        Deployment deployment = deploymentRepository
                .findByRequestIdForUpdate(request.requestId())
                .orElseThrow(() -> new ApplicationException(
                        HttpStatus.NOT_FOUND,
                        "Deployment request not found"
                ));

        // Validate application identity

        if (!deployment.getApplication().getName()
                .equals(request.appName())) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Application name mismatch"
            );
        }

        // Validate Jenkins build identity

        if (deployment.getBuildId() != null &&
                !deployment.getBuildId()
                        .equals(request.buildId())) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Jenkins build ID mismatch"
            );
        }

        if (deployment.getSubmissionStatus()
                    == JenkinsSubmissionStatus.PENDING ||
                deployment.getSubmissionStatus()
                    == JenkinsSubmissionStatus.REJECTED) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Deployment has not been submitted to Jenkins"
            );
        }

        DeploymentStatus current = deployment.getStatus();
        DeploymentStatus incoming = request.status();

        boolean integrationTest =
                Boolean.TRUE.equals(request.integrationTest());

        // Test pipeline must not report real deployment success

        if (integrationTest &&
                incoming == DeploymentStatus.SUCCESS) {

            incoming = DeploymentStatus.TEST_COMPLETED;
        }

        if (incoming == DeploymentStatus.TEST_COMPLETED
                && !integrationTest) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Integration test flag is required"
            );
        }

        if (integrationTest &&
                incoming != DeploymentStatus.BUILDING &&
                incoming != DeploymentStatus.TESTING &&
                incoming != DeploymentStatus.TEST_COMPLETED &&
                incoming != DeploymentStatus.FAILED &&
                incoming != DeploymentStatus.CANCELLED) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid integration test status"
            );
        }

        // Prevent terminal records from being overwritten

        if (TERMINAL_STATUSES.contains(current)) {

            if (current == incoming) {
                return DeploymentResponse.fromEntity(deployment);
            }

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Deployment has already completed"
            );
        }

        // Validate lifecycle transition

        if (!isValidTransition(current, incoming)) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Invalid deployment status transition: "
                    + current + " -> " + incoming
            );
        }

        // Freeze image identity after entering the scanning stage.

        if (!integrationTest &&
                (current == DeploymentStatus.SCANNING ||
                 current == DeploymentStatus.DEPLOYING ||
                 current == DeploymentStatus.VERIFYING)) {

            if (!isBlank(request.imageTag()) &&
                    !request.imageTag().equals(
                            deployment.getImageTag())) {

                throw new ApplicationException(
                        HttpStatus.CONFLICT,
                        "Scanned image identity cannot be changed"
                );
            }
        }

        if (incoming == DeploymentStatus.SCANNING &&
                isBlank(request.imageTag()) &&
                isBlank(deployment.getImageTag())) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Image identity is required before scanning"
            );
        }

        // Fail closed unless a valid scan approves this image.

        if (!integrationTest &&
                (incoming == DeploymentStatus.DEPLOYING ||
                 incoming == DeploymentStatus.VERIFYING ||
                 incoming == DeploymentStatus.SUCCESS)) {

            enforceSecurityGate(deployment);
        }

        // A real successful deployment requires deployment metadata

        if (incoming == DeploymentStatus.SUCCESS) {

            if (current != DeploymentStatus.VERIFYING ||
                    isBlank(request.serviceUrl()) ||
                    isBlank(request.imageTag()) ||
                    isBlank(request.namespace()) ||
                    isBlank(request.commitHash())) {

                throw new ApplicationException(
                        HttpStatus.BAD_REQUEST,
                        "Verified deployment metadata is required"
                );
            }
        }

        deployment.setBuildId(request.buildId());

        deployment.setBuildUrl(
                "http://localhost:8080/job/"
                + "uptimeops-deployment/"
                + request.buildId() + "/"
        );

        if (deployment.getStartedAt() == null) {

            deployment.setStartedAt(Instant.now());
        }

        if (!isBlank(request.commitHash())) {
            deployment.setCommitHash(request.commitHash());
        }

        if (!isBlank(request.imageTag())) {
            deployment.setImageTag(request.imageTag());
        }

        if (!isBlank(request.namespace())) {
            deployment.setNamespace(request.namespace());
        }

        if (!integrationTest &&
                !isBlank(request.serviceUrl())) {

            deployment.setServiceUrl(request.serviceUrl());
        }

        if (incoming == DeploymentStatus.SUCCESS) {

            activateManagedApplication(deployment, request);
        }

        deployment.setStatus(incoming);

        if (!isBlank(request.message())) {

            deployment.setMessage(request.message());
        }

        if (TERMINAL_STATUSES.contains(incoming)) {

            deployment.setCompletedAt(Instant.now());
        }

        Deployment saved =
                deploymentRepository.saveAndFlush(deployment);

        return DeploymentResponse.fromEntity(saved);
    }

    private void activateManagedApplication(
            Deployment deployment,
            DeploymentWebhookRequest request) {

        String approvedServiceUrl =
                "http://40.192.100.121:30081";

        if (!approvedServiceUrl.equals(request.serviceUrl()) ||
                !"default".equals(request.namespace())) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Unapproved managed application endpoint"
            );
        }

        Application application = applicationRepository
                .findByIdForUpdate(
                        deployment.getApplication().getId())
                .orElseThrow(() -> new ApplicationException(
                        HttpStatus.NOT_FOUND,
                        "Managed application not found"
                ));

        if (application.getType() != ApplicationType.MANAGED ||
                !"demoshop-managed".equals(application.getName())) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Application is not an approved managed target"
            );
        }

        application.setNamespace(request.namespace());

        application.setServiceUrl(approvedServiceUrl);

        application.setHealthUrl(
                approvedServiceUrl + "/actuator/health");

        application.setMonitoringEnabled(true);

        // The monitoring scheduler will independently verify health.
        application.setStatus(ApplicationStatus.UNKNOWN);

        application.setLastCheckedAt(null);

        applicationRepository.save(application);
    }

    private void enforceSecurityGate(Deployment deployment) {

        SecurityScan scan = securityScanRepository
                .findFirstByDeploymentIdOrderByCreatedAtDesc(
                        deployment.getId())
                .orElseThrow(() -> new ApplicationException(
                        HttpStatus.CONFLICT,
                        "Security gate blocked: no scan result"
                ));

        if (isBlank(deployment.getImageTag()) ||
                !deployment.getImageTag().equals(scan.getImageTag())) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Security gate blocked: image mismatch"
            );
        }

        if (scan.getStatus() != SecurityScanStatus.PASS &&
                scan.getStatus() != SecurityScanStatus.WARN) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Security gate blocked: " + scan.getStatus()
            );
        }
    }

    private boolean isValidTransition(
            DeploymentStatus current,
            DeploymentStatus incoming) {

        if (current == incoming) {
            return true;
        }

        if (incoming == DeploymentStatus.FAILED ||
                incoming == DeploymentStatus.CANCELLED) {

            return true;
        }

        return switch (current) {

            case QUEUED ->
                    incoming == DeploymentStatus.BUILDING;

            case BUILDING ->
                    incoming == DeploymentStatus.TESTING ||
                    incoming == DeploymentStatus.TEST_COMPLETED;

            case TESTING ->
                    incoming == DeploymentStatus.SCANNING ||
                    incoming == DeploymentStatus.TEST_COMPLETED;

            case SCANNING ->
                    incoming == DeploymentStatus.DEPLOYING;

            case DEPLOYING ->
                    incoming == DeploymentStatus.VERIFYING;

            case VERIFYING ->
                    incoming == DeploymentStatus.SUCCESS;

            default -> false;
        };
    }

    private boolean isBlank(String value) {

        return value == null || value.isBlank();
    }
}
