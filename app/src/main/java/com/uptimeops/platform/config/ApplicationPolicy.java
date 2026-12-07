
package com.uptimeops.platform.config;

import com.uptimeops.platform.exception.ApplicationException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ApplicationPolicy {

    private final String allowedRepository;
    private final String allowedBranch;
    private final Set<String> allowedHealthUrls;

    public ApplicationPolicy(

        @Value("${uptimeops.policy.allowed-repository}")
        String allowedRepository,

        @Value("${uptimeops.policy.allowed-branch}")
        String allowedBranch,

        @Value("${uptimeops.policy.allowed-health-urls}")
        String allowedHealthUrls

    ) {

        this.allowedRepository =
                allowedRepository.trim();

        this.allowedBranch =
                allowedBranch.trim();

        this.allowedHealthUrls =
                Arrays.stream(allowedHealthUrls.split(","))
                        .map(String::trim)
                        .filter(url -> !url.isBlank())
                        .collect(Collectors.toUnmodifiableSet());
    }

    public void validateRepository(
            String repositoryUrl,
            String branch) {

        if (repositoryUrl == null ||
                repositoryUrl.isBlank()) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "GitHub repository URL is required"
            );
        }

        if (!allowedRepository.equals(repositoryUrl)) {

            throw new ApplicationException(
                    HttpStatus.FORBIDDEN,
                    "Repository is not approved for deployment"
            );
        }

        if (branch == null || branch.isBlank()) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Git branch is required"
            );
        }

        if (!allowedBranch.equals(branch)) {

            throw new ApplicationException(
                    HttpStatus.FORBIDDEN,
                    "Git branch is not approved for deployment"
            );
        }
    }


    public boolean isApprovedHealthUrl(String healthUrl) {

        return allowedHealthUrls.contains(healthUrl);
    }

    public void validateHealthUrl(String healthUrl) {

        if (healthUrl == null || healthUrl.isBlank()) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Health URL is required");
        }

        if (isApprovedHealthUrl(healthUrl)) {
            return;
        }

        try {

            PublicWebsitePolicy.validateUrl(healthUrl);

        } catch (IllegalArgumentException exception) {

            throw new ApplicationException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a valid public HTTPS website URL");
        }
    }
}
