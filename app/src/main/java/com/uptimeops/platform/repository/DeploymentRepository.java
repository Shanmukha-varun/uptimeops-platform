
package com.uptimeops.platform.repository;

import com.uptimeops.platform.entity.Deployment;
import com.uptimeops.platform.enums.DeploymentStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeploymentRepository
        extends JpaRepository<Deployment, Long> {

    Optional<Deployment> findByRequestId(
            String requestId
    );

    List<Deployment> findTop50ByApplicationIdOrderByCreatedAtDesc(
            Long applicationId
    );

    Optional<Deployment> findFirstByApplicationIdOrderByCreatedAtDesc(
            Long applicationId
    );

    Optional<Deployment> findFirstByApplicationIdAndStatusOrderByCreatedAtDesc(
            Long applicationId,
            DeploymentStatus status
    );

    List<Deployment> findTop50ByOrderByCreatedAtDesc();

    List<Deployment> findByStatus(
            DeploymentStatus status
    );

    long countByStatus(
            DeploymentStatus status
    );

    boolean existsByApplicationIdAndStatusIn(
            Long applicationId,
            Collection<DeploymentStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Deployment d WHERE d.id = :id")
    Optional<Deployment> findByIdForUpdate(
            @Param("id") Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Deployment d WHERE d.requestId = :requestId")
    Optional<Deployment> findByRequestIdForUpdate(
            @Param("requestId") String requestId
    );
}
