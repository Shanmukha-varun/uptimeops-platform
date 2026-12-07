
package com.uptimeops.platform.service;

import com.uptimeops.platform.config.ApplicationPolicy;
import com.uptimeops.platform.dto.ApplicationRequest;
import com.uptimeops.platform.dto.ApplicationResponse;
import com.uptimeops.platform.entity.Application;
import com.uptimeops.platform.enums.ApplicationStatus;
import com.uptimeops.platform.enums.ApplicationType;
import com.uptimeops.platform.exception.ApplicationException;
import com.uptimeops.platform.repository.ApplicationRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationPolicy applicationPolicy;

    public ApplicationService(
            ApplicationRepository applicationRepository,
            ApplicationPolicy applicationPolicy) {

        this.applicationRepository = applicationRepository;
        this.applicationPolicy = applicationPolicy;
    }

    // Register a new application
    @Transactional
    public ApplicationResponse registerApplication(
            ApplicationRequest request) {
        if (applicationRepository.countByArchivedAtIsNull() >= 20) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Maximum application limit reached (20 applications)"
            );
        }
        String name = request.name()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (applicationRepository.existsByName(name)) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Application name already exists"
            );
        }

        Application application = new Application();

        application.setName(name);
        application.setDescription(request.description());
        application.setType(request.type());

        application.setStatus(ApplicationStatus.UNKNOWN);

        application.setMonitoringEnabled(false);
        application.setAutoRecoveryEnabled(false);

        if (request.type() == ApplicationType.EXTERNAL) {

            configureExternalApplication(
                    application, request);

        } else if (request.type() == ApplicationType.MANAGED) {

            configureManagedApplication(
                    application, request);

        } else {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported application type"
            );
        }

        try {

            Application savedApplication =
                    applicationRepository.saveAndFlush(application);

            return ApplicationResponse.fromEntity(
                    savedApplication);

        } catch (DataIntegrityViolationException exception) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Application conflicts with an existing record"
            );
        }
    }

    // Configure an external monitoring target
    private void configureExternalApplication(
            Application application,
            ApplicationRequest request) {

        if (hasText(request.repositoryUrl()) ||
                hasText(request.branch())) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "External applications cannot specify a repository or branch"
            );
        }

        applicationPolicy.validateHealthUrl(
                request.healthUrl());

        application.setHealthUrl(request.healthUrl());

        application.setMonitoringEnabled(true);

        application.setRepositoryUrl(null);
        application.setBranch(null);
        application.setNamespace(null);
        application.setServiceUrl(null);

        application.setAutoRecoveryEnabled(false);
    }

    // Configure a managed deployment target
    private void configureManagedApplication(
            Application application,
            ApplicationRequest request) {

        applicationPolicy.validateRepository(
                request.repositoryUrl(),
                request.branch());

        if (hasText(request.healthUrl())) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Managed application health URL is assigned after deployment"
            );
        }

        application.setRepositoryUrl(
                request.repositoryUrl());

        application.setBranch(request.branch());

        application.setHealthUrl(null);
        application.setServiceUrl(null);
        application.setNamespace(null);
    }

    // Retrieve all registered applications
    @Transactional(readOnly = true)
    public List<ApplicationResponse> getAllApplications() {

        return applicationRepository.findByArchivedAtIsNull(
                Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(ApplicationResponse::fromEntity)
                .toList();
    }

    // Retrieve an application by ID
    @Transactional(readOnly = true)
    public ApplicationResponse getApplicationById(Long id) {

        Application application =
                applicationRepository.findById(id)
                        .orElseThrow(() ->
                                new ApplicationException(
                                        HttpStatus.NOT_FOUND,
                                        "Application not found"
                                ));

        return ApplicationResponse.fromEntity(application);
    }

    private boolean hasText(String value) {

        return value != null && !value.isBlank();
    }

@Transactional
public ApplicationResponse updateMonitoring(
        Long id, boolean enabled) {

    Application application =
            applicationRepository.findByIdForUpdate(id)
                    .orElseThrow(() ->
                            new ApplicationException(
                                    HttpStatus.NOT_FOUND,
                                    "Application not found"
                            ));
    if (application.getArchivedAt() != null) {

    throw new ApplicationException(
            HttpStatus.CONFLICT,
            "This application has been removed");
}
    if (enabled) {

        if (application.getType() == ApplicationType.MANAGED &&
                (!"http://40.192.100.121:30081".equals(
                        application.getServiceUrl()) ||
                 !"default".equals(application.getNamespace()) ||
                 !"http://40.192.100.121:30081/actuator/health".equals(
                        application.getHealthUrl()))) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Managed application monitoring requires a verified deployment"
            );
        }

        if (!hasText(application.getHealthUrl())) {

            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Application health URL is not configured"
            );
        }

        applicationPolicy.validateHealthUrl(
                application.getHealthUrl());
    }

    if (application.isMonitoringEnabled() != enabled) {

        application.setMonitoringEnabled(enabled);

        application.setStatus(
                ApplicationStatus.UNKNOWN);
    }

    Application updatedApplication =
            applicationRepository.saveAndFlush(application);

    return ApplicationResponse.fromEntity(
            updatedApplication);
}


    @Transactional
    public ApplicationResponse updateAutoRecovery(
            Long id, boolean enabled) {

        Application application = applicationRepository
                .findByIdForUpdate(id)
                .orElseThrow(() -> new ApplicationException(
                        HttpStatus.NOT_FOUND,
                        "Application not found"));

        if (application.getType() != ApplicationType.MANAGED) {
            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Automatic recovery requires a managed application");
        }

        if (enabled &&
                (!hasText(application.getServiceUrl()) ||
                 !hasText(application.getNamespace()))) {
            throw new ApplicationException(
                    HttpStatus.CONFLICT,
                    "Deploy the application before enabling recovery");
        }

        application.setAutoRecoveryEnabled(enabled);

        return ApplicationResponse.fromEntity(
                applicationRepository.saveAndFlush(application));
    }

    @Transactional(readOnly = true)
    public boolean isAutoRecoveryAllowed(String name) {

        return applicationRepository.findByName(name)
                .map(application ->
                    application.getType() == ApplicationType.MANAGED &&
                    application.isAutoRecoveryEnabled() &&
                    hasText(application.getServiceUrl()) &&
                    hasText(application.getNamespace()))
                .orElse(false);
    }
    @Transactional
public void removeApplication(Long id) {

    Application application =
            applicationRepository.findByIdForUpdate(id)
                    .orElseThrow(() ->
                        new ApplicationException(
                            HttpStatus.NOT_FOUND,
                            "Application not found"));

    if (application.getType() != ApplicationType.EXTERNAL) {

        throw new ApplicationException(
                HttpStatus.CONFLICT,
                "Only external applications can be removed");
    }

    if (application.getArchivedAt() != null) {
        return;
    }

    application.setMonitoringEnabled(false);

    application.setAutoRecoveryEnabled(false);

    application.setStatus(ApplicationStatus.UNKNOWN);

    application.setArchivedAt(java.time.Instant.now());

    applicationRepository.saveAndFlush(application);
}

}
