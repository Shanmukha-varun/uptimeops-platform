
package com.uptimeops.platform.entity;

import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.enums.ApplicationStatus;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status =
            ApplicationStatus.UNKNOWN;

    @Column(name = "repository_url", length = 500)
    private String repositoryUrl;

    @Column(length = 100)
    private String branch;

    @Column(name = "health_url", length = 1000)
    private String healthUrl;

    @Column(name = "service_url", length = 1000)
    private String serviceUrl;

    @Column(length = 63)
    private String namespace;

    @Column(name = "monitoring_enabled", nullable = false)
    private boolean monitoringEnabled = false;

    @Column(name = "auto_recovery_enabled", nullable = false)
    private boolean autoRecoveryEnabled = false;

    @Column(name = "archived_at")
private Instant archivedAt;

@Column(name = "last_checked_at")
private Instant lastCheckedAt;

    @Column(name = "created_at", nullable = false,
            updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Application() {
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ApplicationType getType() {
        return type;
    }

    public void setType(ApplicationType type) {
        this.type = type;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public void setStatus(ApplicationStatus status) {
        this.status = status;
    }

    public String getRepositoryUrl() {
        return repositoryUrl;
    }

    public void setRepositoryUrl(String repositoryUrl) {
        this.repositoryUrl = repositoryUrl;
    }

    public String getBranch() {
        return branch;
    }

    public void setBranch(String branch) {
        this.branch = branch;
    }

    public String getHealthUrl() {
        return healthUrl;
    }

    public void setHealthUrl(String healthUrl) {
        this.healthUrl = healthUrl;
    }

    public String getServiceUrl() {
        return serviceUrl;
    }

    public void setServiceUrl(String serviceUrl) {
        this.serviceUrl = serviceUrl;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public boolean isMonitoringEnabled() {
        return monitoringEnabled;
    }

    public void setMonitoringEnabled(
            boolean monitoringEnabled) {

        this.monitoringEnabled = monitoringEnabled;
    }

    public boolean isAutoRecoveryEnabled() {
        return autoRecoveryEnabled;
    }

    public void setAutoRecoveryEnabled(
            boolean autoRecoveryEnabled) {

        this.autoRecoveryEnabled = autoRecoveryEnabled;
    }

    public Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    public void setLastCheckedAt(Instant lastCheckedAt) {
        this.lastCheckedAt = lastCheckedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
    public Instant getArchivedAt() {
    return archivedAt;
}

public void setArchivedAt(Instant archivedAt) {
    this.archivedAt = archivedAt;
}
}
