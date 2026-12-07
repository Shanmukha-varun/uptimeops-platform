
package com.uptimeops.platform.repository;

import com.uptimeops.platform.entity.SecurityScan;
import com.uptimeops.platform.enums.SecurityScanStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecurityScanRepository
        extends JpaRepository<SecurityScan, Long> {

    List<SecurityScan>
    findTop50ByDeploymentIdOrderByCreatedAtDesc(
            Long deploymentId);

    Optional<SecurityScan>
    findFirstByDeploymentIdOrderByCreatedAtDesc(
            Long deploymentId);

    List<SecurityScan>
    findTop50ByDeploymentApplicationIdOrderByCreatedAtDesc(
            Long applicationId);

    List<SecurityScan>
    findTop50ByOrderByCreatedAtDesc();

    List<SecurityScan>
    findByStatus(SecurityScanStatus status);

    long countByStatus(SecurityScanStatus status);

}
