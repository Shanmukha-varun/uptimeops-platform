
package com.uptimeops.platform.repository;

import com.uptimeops.platform.dto.HealthStatistics;
import com.uptimeops.platform.entity.HealthCheck;
import com.uptimeops.platform.enums.HealthCheckStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface HealthCheckRepository
        extends JpaRepository<HealthCheck, Long> {

    List<HealthCheck>
    findTop50ByApplicationIdOrderByCheckedAtDesc(
            Long applicationId);

    Optional<HealthCheck>
    findFirstByApplicationIdOrderByCheckedAtDesc(
            Long applicationId);

    long countByApplicationIdAndCheckedAtBetween(

            Long applicationId,
            Instant start,
            Instant end
    );

    long countByApplicationIdAndStatusAndCheckedAtBetween(

            Long applicationId,
            HealthCheckStatus status,
            Instant start,
            Instant end
    );

    @Query("""
        SELECT new com.uptimeops.platform.dto.HealthStatistics(
            AVG(h.responseTimeMs),
            MIN(h.responseTimeMs),
            MAX(h.responseTimeMs)
        )
        FROM HealthCheck h
        WHERE h.application.id = :applicationId
          AND h.status = :status
          AND h.checkedAt BETWEEN :start AND :end
          AND h.responseTimeMs IS NOT NULL
        """)
    HealthStatistics calculateResponseTimeStatistics(

            @Param("applicationId")
            Long applicationId,

            @Param("status")
            HealthCheckStatus status,

            @Param("start")
            Instant start,

            @Param("end")
            Instant end
    );

    Optional<HealthCheck>
    findFirstByApplicationIdAndCheckedAtBetweenOrderByCheckedAtDesc(

            Long applicationId,
            Instant start,
            Instant end
    );
}
