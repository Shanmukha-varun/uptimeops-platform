
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.*;
import com.uptimeops.platform.entity.Deployment;
import com.uptimeops.platform.entity.SecurityScan;
import com.uptimeops.platform.enums.DeploymentStatus;
import com.uptimeops.platform.enums.SecurityScanStatus;
import com.uptimeops.platform.exception.ApplicationException;
import com.uptimeops.platform.repository.DeploymentRepository;
import com.uptimeops.platform.repository.SecurityScanRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SecurityScanService {

    private final SecurityScanRepository scanRepository;
    private final DeploymentRepository deploymentRepository;

    public SecurityScanService(
            SecurityScanRepository scanRepository,
            DeploymentRepository deploymentRepository) {

        this.scanRepository = scanRepository;
        this.deploymentRepository = deploymentRepository;
    }

    @Transactional
    public SecurityScanResponse recordScan(
            SecurityScanRequest request) {

        Deployment deployment = deploymentRepository
            .findByRequestIdForUpdate(request.requestId())
            .orElseThrow(() -> new ApplicationException(
                HttpStatus.NOT_FOUND,
                "Deployment not found"
            ));

        if (deployment.getStatus()
                != DeploymentStatus.SCANNING) {

            throw new ApplicationException(
                HttpStatus.CONFLICT,
                "Deployment is not in scanning stage"
            );
        }

        if (deployment.getImageTag() == null ||
                !deployment.getImageTag()
                    .equals(request.imageTag())) {

            throw new ApplicationException(
                HttpStatus.CONFLICT,
                "Deployment image tag mismatch"
            );
        }

        SecurityScanStatus calculatedStatus =
                calculateStatus(request);

        SecurityScan scan = new SecurityScan();

        scan.setDeployment(deployment);
        scan.setScanner("Trivy");
        scan.setScannerVersion(request.scannerVersion());
        scan.setImageTag(request.imageTag());

        scan.setCriticalCount(request.criticalCount());
        scan.setHighCount(request.highCount());
        scan.setMediumCount(request.mediumCount());
        scan.setLowCount(request.lowCount());
        scan.setUnknownCount(request.unknownCount());

        scan.setStatus(calculatedStatus);
        scan.setMessage(request.message());
        scan.setScannedAt(Instant.now());

        return SecurityScanResponse.fromEntity(
            scanRepository.saveAndFlush(scan)
        );
    }

    private SecurityScanStatus calculateStatus(
            SecurityScanRequest request) {

        if ("ERROR".equals(request.status())) {
            return SecurityScanStatus.ERROR;
        }

        if (request.criticalCount() == null ||
                request.highCount() == null) {

            return SecurityScanStatus.ERROR;
        }

        SecurityScanStatus calculated;

        if (request.criticalCount() > 0) {

            calculated = SecurityScanStatus.FAIL;

        } else if (request.highCount() > 0) {

            calculated = SecurityScanStatus.WARN;

        } else {

            calculated = SecurityScanStatus.PASS;
        }

        if (!calculated.name().equals(request.status())) {
            return SecurityScanStatus.ERROR;
        }

        return calculated;
    }

    @Transactional(readOnly = true)
    public List<SecurityScanResponse> getAllScans() {

        return scanRepository
            .findTop50ByOrderByCreatedAtDesc()
            .stream()
            .map(SecurityScanResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<SecurityScanResponse> getDeploymentScans(
            Long deploymentId) {

        if (!deploymentRepository.existsById(deploymentId)) {

            throw new ApplicationException(
                HttpStatus.NOT_FOUND,
                "Deployment not found"
            );
        }

        return scanRepository
            .findTop50ByDeploymentIdOrderByCreatedAtDesc(
                deploymentId
            )
            .stream()
            .map(SecurityScanResponse::fromEntity)
            .toList();
    }
}
