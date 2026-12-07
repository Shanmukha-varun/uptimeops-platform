
package com.uptimeops.platform.service;

import com.uptimeops.platform.dto.JenkinsConnectionResponse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.ProxySelector;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.nio.charset.StandardCharsets;

import java.time.Duration;
import java.time.Instant;

import java.util.Base64;

import com.uptimeops.platform.dto.JenkinsTriggerResponse;
import com.uptimeops.platform.enums.JenkinsSubmissionStatus;

import java.net.URLEncoder;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class JenkinsClient {

    private final HttpClient httpClient;

    private final ObjectMapper objectMapper;

    private final String jenkinsUrl;

    private final String username;

    private final String apiToken;

    private final String jobName;

    private final Duration requestTimeout;

    public JenkinsClient(

            ObjectMapper objectMapper,

            @Value("${uptimeops.jenkins.url}")
            String jenkinsUrl,

            @Value("${uptimeops.jenkins.username}")
            String username,

            @Value("${uptimeops.jenkins.api-token}")
            String apiToken,

            @Value("${uptimeops.jenkins.job-name}")
            String jobName,

            @Value("${uptimeops.jenkins.connect-timeout:3000}")
            long connectTimeout,

            @Value("${uptimeops.jenkins.request-timeout:10000}")
            long requestTimeout) {

        this.objectMapper = objectMapper;

        this.jenkinsUrl =
                jenkinsUrl.replaceAll("/+$", "");

        this.username = username;

        this.apiToken = apiToken;

        this.jobName = jobName;

        this.requestTimeout =
                Duration.ofMillis(requestTimeout);

        // Restrict Jenkins integration to our local server
        if (!this.jenkinsUrl.equals(
                    "http://127.0.0.1:8080")
                && !this.jenkinsUrl.equals(
                    "http://localhost:8080")) {

            throw new IllegalArgumentException(
                    "Unapproved Jenkins server URL");
        }

        if (!jobName.matches("[a-zA-Z0-9_-]+")) {

            throw new IllegalArgumentException(
                    "Invalid Jenkins job name");
        }

        this.httpClient = HttpClient.newBuilder()

                .connectTimeout(
                        Duration.ofMillis(connectTimeout))

                .followRedirects(
                        HttpClient.Redirect.NEVER)

                .proxy(ProxySelector.of(null))

                .build();
    }


public JenkinsTriggerResponse triggerBuild(

        String requestId,

        String repositoryUrl,

        String branch,

        String applicationName) {

    if (!isConfigured()) {

        return triggerResponse(

                requestId,

                JenkinsSubmissionStatus.REJECTED,

                null, null, null,

                "Jenkins credentials are not configured"
        );
    }

    // Validate deployment parameters
    if (requestId == null ||
            !requestId.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-" +
                "[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-" +
                "[0-9a-fA-F]{12}")) {

        return triggerResponse(

                requestId,

                JenkinsSubmissionStatus.REJECTED,

                null, null, null,

                "Invalid deployment request ID"
        );
    }

    if (!"https://github.com/Shanmukha-varun/uptimeops-sample-spring-app"
            .equals(repositoryUrl)
            || !"main".equals(branch)
            || !"demoshop-managed".equals(applicationName)) {

        return triggerResponse(

                requestId,

                JenkinsSubmissionStatus.REJECTED,

                null, null, null,

                "Deployment parameters are not approved"
        );
    }

    String formData =

            "REQUEST_ID=" + encode(requestId)

            + "&REPO_URL=" + encode(repositoryUrl)

            + "&BRANCH=" + encode(branch)

            + "&APP_NAME=" + encode(applicationName);

    try {

        HttpRequest request = HttpRequest.newBuilder()

                .uri(URI.create(
                        jenkinsUrl
                        + "/job/"
                        + jobName
                        + "/buildWithParameters"
                ))

                .timeout(requestTimeout)

                .header(
                        "Authorization",
                        createAuthorizationHeader()
                )

                .header(
                        "Content-Type",
                        "application/x-www-form-urlencoded"
                )

                .POST(
                        HttpRequest.BodyPublishers
                                .ofString(formData)
                )

                .build();

        HttpResponse<Void> response =
                httpClient.send(

                        request,

                        HttpResponse.BodyHandlers.discarding()
                );

        int statusCode = response.statusCode();

        if (statusCode == 201) {

            String location = response.headers()

                    .firstValue("Location")

                    .orElse(null);

            Long queueId =
                    extractQueueId(location);

            String queueUrl = queueId == null

                    ? null

                    : jenkinsUrl
                        + "/queue/item/"
                        + queueId
                        + "/";

            return triggerResponse(

                    requestId,

                    JenkinsSubmissionStatus.ACCEPTED,

                    queueId,

                    queueUrl,

                    statusCode,

                    queueId == null

                        ? "Jenkins accepted the request, but queue tracking information is unavailable"

                        : "Jenkins accepted the build request"
            );
        }

        if (statusCode == 400
                || statusCode == 401
                || statusCode == 403
                || statusCode == 404
                || statusCode == 405) {

            return triggerResponse(

                    requestId,

                    JenkinsSubmissionStatus.REJECTED,

                    null, null,

                    statusCode,

                    "Jenkins rejected the build request"
            );
        }

        return triggerResponse(

                requestId,

                JenkinsSubmissionStatus.UNKNOWN,

                null, null,

                statusCode,

                "Jenkins submission outcome is uncertain. Do not retry automatically."
        );

    } catch (InterruptedException exception) {

        Thread.currentThread().interrupt();

        return triggerResponse(

                requestId,

                JenkinsSubmissionStatus.UNKNOWN,

                null, null, null,

                "Jenkins submission interrupted. Verification required."
        );

    } catch (IOException exception) {

        return triggerResponse(

                requestId,

                JenkinsSubmissionStatus.UNKNOWN,

                null, null, null,

                "Jenkins communication failed. Submission may have been accepted."
        );
    }
}

private String encode(String value) {

    return URLEncoder.encode(
            value,
            StandardCharsets.UTF_8
    );
}

private Long extractQueueId(String location) {

    if (location == null) {
        return null;
    }

    try {

        URI uri = URI.create(location);

        String path = uri.getPath();

        if (path == null) {
            return null;
        }

        Matcher matcher = Pattern

                .compile("^/queue/item/([0-9]+)/?$")

                .matcher(path);

        if (matcher.matches()) {

            return Long.parseLong(
                    matcher.group(1)
            );
        }

    } catch (IllegalArgumentException exception) {

        return null;
    }

    return null;
}

private JenkinsTriggerResponse triggerResponse(

        String requestId,

        JenkinsSubmissionStatus status,

        Long queueId,

        String queueUrl,

        Integer httpStatusCode,

        String message) {

    return new JenkinsTriggerResponse(

            requestId,

            status,

            queueId,

            queueUrl,

            httpStatusCode,

            message,

            Instant.now()
    );
}

    public boolean isConfigured() {

        return !username.isBlank()
                && !apiToken.isBlank();
    }

    public JenkinsConnectionResponse checkConnection() {

        if (!isConfigured()) {

            return response(
                    false, false, false,
                    null, false, null,
                    "Jenkins credentials are not configured"
            );
        }

        boolean connected = false;
        boolean authenticated = false;
        String authenticatedUser = null;
        Integer lastStatus = null;

        try {

            HttpResponse<String> identityResponse =
                    sendGet("/whoAmI/api/json");

            connected = true;
            lastStatus = identityResponse.statusCode();

            if (lastStatus != 200) {

                return response(
                        true, true, false,
                        null, false, lastStatus,
                        "Jenkins authentication request failed"
                );
            }

            JsonNode identity = objectMapper.readTree(
                    identityResponse.body());

            authenticated =
                    identity.path("authenticated").asBoolean(false)
                    && !identity.path("anonymous").asBoolean(true);

            if (!authenticated) {

                return response(
                        true, true, false,
                        null, false, lastStatus,
                        "Jenkins authentication failed"
                );
            }

            authenticatedUser =
                    identity.path("name").asText();

            HttpResponse<String> jobResponse =
                    sendGet(
                            "/job/" + jobName + "/api/json"
                    );

            lastStatus = jobResponse.statusCode();

            boolean jobExists = lastStatus == 200;

            String message;

            if (jobExists) {

                message =
                    "Jenkins connected and deployment job available";

            } else if (lastStatus == 404) {

                message =
                    "Jenkins connected. Deployment job not found or not visible";

            } else {

                message =
                    "Jenkins connected. Deployment job check failed";
            }

            return response(

                    true,
                    true,
                    true,
                    authenticatedUser,
                    jobExists,
                    lastStatus,
                    message
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            return response(
                    true, connected, authenticated,
                    authenticatedUser, false, lastStatus,
                    "Jenkins connection check interrupted"
            );

        } catch (IOException exception) {

            return response(
                    true, connected, authenticated,
                    authenticatedUser, false, lastStatus,
                    "Jenkins communication failed"
            );
        }
    }

    private HttpResponse<String> sendGet(String path)
            throws IOException, InterruptedException {

        HttpRequest request = HttpRequest.newBuilder()

                .uri(URI.create(jenkinsUrl + path))

                .timeout(requestTimeout)

                .header(
                        "Authorization",
                        createAuthorizationHeader()
                )

                .header("Accept", "application/json")

                .GET()

                .build();

        return httpClient.send(

                request,

                HttpResponse.BodyHandlers.ofString()
        );
    }

    private String createAuthorizationHeader() {

        String credentials =
                username + ":" + apiToken;

        String encodedCredentials =
                Base64.getEncoder().encodeToString(

                        credentials.getBytes(
                                StandardCharsets.UTF_8)
                );

        return "Basic " + encodedCredentials;
    }

    private JenkinsConnectionResponse response(

            boolean configured,

            boolean connected,

            boolean authenticated,

            String authenticatedUser,

            boolean jobExists,

            Integer httpStatusCode,

            String message) {

        return new JenkinsConnectionResponse(

                configured,

                connected,

                authenticated,

                authenticatedUser,

                jobName,

                jobExists,

                httpStatusCode,

                message,

                Instant.now()
        );
    }
}
