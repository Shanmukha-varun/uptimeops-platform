
package com.uptimeops.platform.entity;

import com.uptimeops.platform.enums.DeploymentStatus;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;
import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

@Entity
@Table(
    name = "deployments",
    indexes = {
        @Index(
            name = "idx_deployment_app_time",
            columnList = "application_id, created_at"
        )
    }
)
public class Deployment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "application_id",
        nullable = false
    )
    private Application application;

@Enumerated(EnumType.STRING)
@Column(nullable = false, length = 20)
private JenkinsSubmissionStatus submissionStatus =
        JenkinsSubmissionStatus.PENDING;

private Long queueId;

@Column(length = 1000)
private String queueUrl;

private Integer submissionHttpCode;

private Instant submittedAt;

    @Column(
        name = "request_id",
        nullable = false,
        unique = true,
        updatable = false,
        length = 36
    )
    private String requestId = UUID.randomUUID().toString();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DeploymentStatus status =
            DeploymentStatus.QUEUED;

    @Column(name = "repository_url",
            nullable = false, length = 500)
    private String repositoryUrl;

    @Column(nullable = false, length = 100)
    private String branch;

    @Column(name = "commit_hash", length = 64)
    private String commitHash;

    @Column(name = "build_id", length = 100)
    private String buildId;

    @Column(name = "build_url", length = 1000)
    private String buildUrl;

    @Column(name = "image_tag", length = 500)
    private String imageTag;

    @Column(length = 63)
    private String namespace;

    @Column(name = "service_url", length = 1000)
    private String serviceUrl;

    @Column(length = 2000)
    private String message;

    @Column(name = "created_at",
            nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Deployment() {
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

    public Application getApplication() {
        return application;
    }

    public void setApplication(Application application) {
        this.application = application;
    }

    public String getRequestId() {
        return requestId;
    }

    public DeploymentStatus getStatus() {
        return status;
    }

    public void setStatus(DeploymentStatus status) {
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

    public String getCommitHash() {
        return commitHash;
    }

    public void setCommitHash(String commitHash) {
        this.commitHash = commitHash;
    }

    public String getBuildId() {
        return buildId;
    }

    public void setBuildId(String buildId) {
        this.buildId = buildId;
    }

    public String getBuildUrl() {
        return buildUrl;
    }

    public void setBuildUrl(String buildUrl) {
        this.buildUrl = buildUrl;
    }

    public String getImageTag() {
        return imageTag;
    }

    public void setImageTag(String imageTag) {
        this.imageTag = imageTag;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public String getServiceUrl() {
        return serviceUrl;
    }

    public void setServiceUrl(String serviceUrl) {
        this.serviceUrl = serviceUrl;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

public JenkinsSubmissionStatus getSubmissionStatus() {
    return submissionStatus;
}

public void setSubmissionStatus(
        JenkinsSubmissionStatus submissionStatus) {

    this.submissionStatus = submissionStatus;
}

public Long getQueueId() {
    return queueId;
}

public void setQueueId(Long queueId) {
    this.queueId = queueId;
}

public String getQueueUrl() {
    return queueUrl;
}

public void setQueueUrl(String queueUrl) {
    this.queueUrl = queueUrl;
}

public Integer getSubmissionHttpCode() {
    return submissionHttpCode;
}

public void setSubmissionHttpCode(
        Integer submissionHttpCode) {

    this.submissionHttpCode = submissionHttpCode;
}

public Instant getSubmittedAt() {
    return submittedAt;
}

public void setSubmittedAt(Instant submittedAt) {
    this.submittedAt = submittedAt;
}

}
