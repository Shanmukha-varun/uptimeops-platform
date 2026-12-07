
package com.uptimeops.platform.repository;

import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.enums.ApplicationStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRepository
        extends JpaRepository<Application, Long> {

    Optional<Application> findByName(String name);

    boolean existsByName(String name);

    List<Application> findByType(ApplicationType type);

    List<Application> findByStatus(ApplicationStatus status);

    List<Application> findByMonitoringEnabledTrue();

    long countByStatus(ApplicationStatus status);

    long countByType(ApplicationType type);

    // Active application records

    List<Application> findByArchivedAtIsNull(Sort sort);

    long countByArchivedAtIsNull();

    long countByStatusAndArchivedAtIsNull(
            ApplicationStatus status);

    long countByTypeAndArchivedAtIsNull(
            ApplicationType type);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Application a WHERE a.id = :id")
    Optional<Application> findByIdForUpdate(
            @Param("id") Long id);
}
