
package com.uptimeops.platform.entity;

import com.uptimeops.platform.enums.SecurityScanStatus;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "security_scans",
    indexes = {
        @Index(
            name = "idx_scan_deployment_time",
            columnList = "deployment_id, scanned_at"
        )
    }
)
public class SecurityScan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "deployment_id",
        nullable = false
    )
    private Deployment deployment;

    @Column(nullable = false, length = 50)
    private String scanner = "Trivy";

    @Column(name = "scanner_version", length = 50)
    private String scannerVersion;

    @Column(name = "image_tag", nullable = false,
            length = 500)
    private String imageTag;

    @Column(name = "critical_count")
    private Integer criticalCount;

    @Column(name = "high_count")
    private Integer highCount;

    @Column(name = "medium_count")
    private Integer mediumCount;

    @Column(name = "low_count")
    private Integer lowCount;

    @Column(name = "unknown_count")
    private Integer unknownCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SecurityScanStatus status =
            SecurityScanStatus.PENDING;

    @Column(name = "report_url", length = 1000)
    private String reportUrl;

    @Column(length = 2000)
    private String message;

    @Column(name = "scanned_at")
    private Instant scannedAt;

    @Column(name = "created_at",
            nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SecurityScan() {
    }

    @PrePersist
    public void onCreate() {

        createdAt = Instant.now();
        updatedAt = createdAt;

    }

    @PreUpdate
    public void onUpdate() {

        updatedAt = Instant.now();

    }

    public Long getId() {
        return id;
    }

    public Deployment getDeployment() {
        return deployment;
    }

    public void setDeployment(Deployment deployment) {
        this.deployment = deployment;
    }

    public String getScanner() {
        return scanner;
    }

    public void setScanner(String scanner) {
        this.scanner = scanner;
    }

    public String getScannerVersion() {
        return scannerVersion;
    }

    public void setScannerVersion(String scannerVersion) {
        this.scannerVersion = scannerVersion;
    }

    public String getImageTag() {
        return imageTag;
    }

    public void setImageTag(String imageTag) {
        this.imageTag = imageTag;
    }

    public Integer getCriticalCount() {
        return criticalCount;
    }

    public void setCriticalCount(Integer criticalCount) {
        this.criticalCount = criticalCount;
    }

    public Integer getHighCount() {
        return highCount;
    }

    public void setHighCount(Integer highCount) {
        this.highCount = highCount;
    }

    public Integer getMediumCount() {
        return mediumCount;
    }

    public void setMediumCount(Integer mediumCount) {
        this.mediumCount = mediumCount;
    }

    public Integer getLowCount() {
        return lowCount;
    }

    public void setLowCount(Integer lowCount) {
        this.lowCount = lowCount;
    }

    public Integer getUnknownCount() {
        return unknownCount;
    }

    public void setUnknownCount(Integer unknownCount) {
        this.unknownCount = unknownCount;
    }

    public SecurityScanStatus getStatus() {
        return status;
    }

    public void setStatus(SecurityScanStatus status) {
        this.status = status;
    }

    public String getReportUrl() {
        return reportUrl;
    }

    public void setReportUrl(String reportUrl) {
        this.reportUrl = reportUrl;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Instant getScannedAt() {
        return scannedAt;
    }

    public void setScannedAt(Instant scannedAt) {
        this.scannedAt = scannedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
