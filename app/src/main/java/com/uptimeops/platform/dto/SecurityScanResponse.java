
package com.uptimeops.platform.dto;

import com.uptimeops.platform.entity.SecurityScan;

import java.time.Instant;

public record SecurityScanResponse(

    Long id,
    Long deploymentId,
    String applicationName,
    String scanner,
    String scannerVersion,
    String imageTag,
    Integer criticalCount,
    Integer highCount,
    Integer mediumCount,
    Integer lowCount,
    Integer unknownCount,
    String status,
    String message,
    Instant scannedAt

) {

    public static SecurityScanResponse fromEntity(
            SecurityScan scan) {

        return new SecurityScanResponse(
            scan.getId(),
            scan.getDeployment().getId(),
            scan.getDeployment().getApplication().getName(),
            scan.getScanner(),
            scan.getScannerVersion(),
            scan.getImageTag(),
            scan.getCriticalCount(),
            scan.getHighCount(),
            scan.getMediumCount(),
            scan.getLowCount(),
            scan.getUnknownCount(),
            scan.getStatus().name(),
            scan.getMessage(),
            scan.getScannedAt()
        );
    }
}
