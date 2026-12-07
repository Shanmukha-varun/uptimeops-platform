
package com.uptimeops.platform.repository;

import com.uptimeops.platform.entity.Deployment;
import com.uptimeops.platform.enums.DeploymentStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

@Repository
public interface DeploymentRepository
        extends JpaRepository<Deployment, Long> {

    Optional<Deployment> findByRequestId(
            String requestId);

    List<Deployment>
    findTop50ByApplicationIdOrderByCreatedAtDesc(
            Long applicationId);

    Optional<Deployment>
    findFirstByApplicationIdOrderByCreatedAtDesc(
            Long applicationId);

    Optional<Deployment>
    findFirstByApplicationIdAndStatusOrderByCreatedAtDesc(
            Long applicationId,
            DeploymentStatus status);

    List<Deployment> findTop50ByOrderByCreatedAtDesc();

    List<Deployment> findByStatus(
            DeploymentStatus status);

    long countByStatus(
            DeploymentStatus status);

    boolean existsByApplicationIdAndStatusIn(
            Long applicationId,
            Collection<DeploymentStatus> statuses);

}
