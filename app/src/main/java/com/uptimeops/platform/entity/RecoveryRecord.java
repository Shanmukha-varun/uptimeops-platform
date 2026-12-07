
package com.uptimeops.platform.entity;

import com.uptimeops.platform.enums.RecoveryAction;
import com.uptimeops.platform.enums.RecoveryStatus;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "recovery_records",
    indexes = {
        @Index(
            name = "idx_recovery_incident_time",
            columnList = "incident_id, created_at"
        )
    },
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_recovery_incident_attempt",
            columnNames = {"incident_id", "attempt_number"}
        )
    }
)
public class RecoveryRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "incident_id",
        nullable = false
    )
    private Incident incident;

    @Column(
        name = "recovery_id",
        nullable = false,
        unique = true,
        updatable = false,
        length = 36
    )
    private String recoveryId =
            UUID.randomUUID().toString();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private RecoveryAction action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecoveryStatus status =
            RecoveryStatus.PENDING;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber = 1;

    @Column(name = "trigger_source",
            nullable = false, length = 50)
    private String triggerSource;

    @Column(length = 63)
    private String namespace;

    @Column(name = "resource_name", length = 253)
    private String resourceName;

    @Column(length = 2000)
    private String details;

    @Column(length = 2000)
    private String outcome;

    @Column(name = "health_verified",
            nullable = false)
    private boolean healthVerified = false;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "created_at",
            nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(unique = true, length = 36)
    private String eventId;

    public RecoveryRecord() {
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

    public Incident getIncident() {
        return incident;
    }

    public void setIncident(Incident incident) {
        this.incident = incident;
    }

    public String getRecoveryId() {
        return recoveryId;
    }

    public RecoveryAction getAction() {
        return action;
    }

    public void setAction(RecoveryAction action) {
        this.action = action;
    }

    public RecoveryStatus getStatus() {
        return status;
    }

    public void setStatus(RecoveryStatus status) {
        this.status = status;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public void setAttemptNumber(int attemptNumber) {
        this.attemptNumber = attemptNumber;
    }

    public String getTriggerSource() {
        return triggerSource;
    }

    public void setTriggerSource(String triggerSource) {
        this.triggerSource = triggerSource;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public String getResourceName() {
        return resourceName;
    }

    public void setResourceName(String resourceName) {
        this.resourceName = resourceName;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    public boolean isHealthVerified() {
        return healthVerified;
    }

    public void setHealthVerified(boolean healthVerified) {
        this.healthVerified = healthVerified;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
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
    public String getEventId() {
    return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }
}
