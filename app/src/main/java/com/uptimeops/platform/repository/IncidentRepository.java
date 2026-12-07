
package com.uptimeops.platform.repository;

import com.uptimeops.platform.entity.Incident;
import com.uptimeops.platform.enums.IncidentStatus;
import com.uptimeops.platform.enums.IncidentSeverity;
import com.uptimeops.platform.enums.IncidentType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentRepository
        extends JpaRepository<Incident, Long> {

    List<Incident>
    findTop50ByApplicationIdOrderByDetectedAtDesc(
            Long applicationId);

    List<Incident>
    findTop50ByOrderByDetectedAtDesc();

    Optional<Incident>
    findFirstByApplicationIdAndTypeAndStatusInOrderByDetectedAtDesc(
            Long applicationId,
            IncidentType type,
            Collection<IncidentStatus> statuses);

    List<Incident> findByStatus(
            IncidentStatus status);

    List<Incident> findByApplicationIdAndStatusIn(
            Long applicationId,
            Collection<IncidentStatus> statuses);

    long countByStatus(
            IncidentStatus status);

    long countBySeverityAndStatusIn(
            IncidentSeverity severity,
            Collection<IncidentStatus> statuses);

    long countByStatusIn(
            Collection<IncidentStatus> statuses);

}
