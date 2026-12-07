
package com.uptimeops.platform.repository;

import com.uptimeops.platform.entity.RecoveryRecord;
import com.uptimeops.platform.enums.RecoveryStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecoveryRecordRepository
        extends JpaRepository<RecoveryRecord, Long> {

    Optional<RecoveryRecord> findByRecoveryId(
            String recoveryId);

    Optional<RecoveryRecord> findByEventId(String eventId);
    List<RecoveryRecord>
    findByIncidentIdOrderByAttemptNumberAsc(
            Long incidentId);

    Optional<RecoveryRecord>
    findFirstByIncidentIdOrderByAttemptNumberDesc(
            Long incidentId);

    List<RecoveryRecord>
    findTop50ByIncidentApplicationIdOrderByCreatedAtDesc(
            Long applicationId);

    List<RecoveryRecord>
    findTop50ByOrderByCreatedAtDesc();

    long countByIncidentId(
            Long incidentId);

    long countByStatus(
            RecoveryStatus status);

    long countByStatusAndHealthVerifiedTrue(
            RecoveryStatus status);

}
