
package com.uptimeops.platform.entity;

import com.uptimeops.platform.enums.HealthCheckStatus;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "health_checks",
    indexes = {
        @Index(
            name = "idx_health_app_time",
            columnList = "application_id, checked_at"
        )
    }
)
public class HealthCheck {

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
    private HealthCheckStatus status;

    @Column(name = "http_status_code")
    private Integer httpStatusCode;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(length = 1000)
    private String message;

    @Column(
        name = "checked_at",
        nullable = false,
        updatable = false
    )
    private Instant checkedAt;

    public HealthCheck() {
    }

    @PrePersist
    public void onCreate() {

        if (checkedAt == null) {
            checkedAt = Instant.now();
        }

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

    public HealthCheckStatus getStatus() {
        return status;
    }

    public void setStatus(HealthCheckStatus status) {
        this.status = status;
    }

    public Integer getHttpStatusCode() {
        return httpStatusCode;
    }

    public void setHttpStatusCode(Integer httpStatusCode) {
        this.httpStatusCode = httpStatusCode;
    }

    public Long getResponseTimeMs() {
        return responseTimeMs;
    }

    public void setResponseTimeMs(Long responseTimeMs) {
        this.responseTimeMs = responseTimeMs;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Instant getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(Instant checkedAt) {
        this.checkedAt = checkedAt;
    }
}
