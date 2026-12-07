
package com.uptimeops.platform.service;

import com.uptimeops.platform.config.ApplicationPolicy;
import com.uptimeops.platform.dto.HealthCheckResult;
import com.uptimeops.platform.enums.HealthCheckStatus;
import com.uptimeops.platform.exception.ApplicationException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
public class HealthCheckClient {

    private static final String LOCAL_DEMO_URL =
            "http://127.0.0.1:8082/actuator/health";

    private final HttpClient httpClient;
    private final ApplicationPolicy applicationPolicy;
    private final Duration requestTimeout;

    public HealthCheckClient(

            ApplicationPolicy applicationPolicy,

            @Value("${uptimeops.monitoring.connect-timeout:3000}")
            long connectTimeout,

            @Value("${uptimeops.monitoring.request-timeout:5000}")
            long requestTimeout) {

        this.applicationPolicy = applicationPolicy;

        this.requestTimeout =
                Duration.ofMillis(requestTimeout);

        this.httpClient = HttpClient.newBuilder()

                .connectTimeout(
                        Duration.ofMillis(connectTimeout))

                .followRedirects(
                        HttpClient.Redirect.NEVER)

                .build();
    }

    public HealthCheckResult check(String healthUrl)
            throws InterruptedException {

        // Reject unauthorized URLs before making a request
        applicationPolicy.validateHealthUrl(healthUrl);

        long startTime = System.nanoTime();

        try {

            URI uri = URI.create(healthUrl);

            validateNetworkTarget(uri);

            HttpRequest request = HttpRequest
                    .newBuilder(uri)
                    .timeout(requestTimeout)
                    .header("User-Agent", "UptimeOps-Monitor/1.0")
                    .GET()
                    .build();

            HttpResponse<Void> response =
                    httpClient.send(
                            request,
                            HttpResponse.BodyHandlers.discarding()
                    );

            long responseTime =
                    elapsedMilliseconds(startTime);

            int statusCode = response.statusCode();

            boolean healthy =
                    statusCode >= 200 && statusCode < 300;

            return new HealthCheckResult(

                    healthy
                            ? HealthCheckStatus.UP
                            : HealthCheckStatus.DOWN,

                    statusCode,

                    responseTime,

                    healthy
                            ? "Health check successful"
                            : "Health check failed: HTTP "
                                    + statusCode,

                    Instant.now()
            );

        } catch (HttpTimeoutException exception) {

            return failure(
                    startTime,
                    "Health check timed out"
            );

        } catch (ConnectException exception) {

            return failure(
                    startTime,
                    "Connection failed"
            );

        } catch (IOException exception) {

            return failure(
                    startTime,
                    "Network or DNS connection failed"
            );

        } catch (IllegalArgumentException exception) {

            return failure(
                    startTime,
                    "Invalid or restricted monitoring target"
            );
        }
    }

    private void validateNetworkTarget(URI uri)
            throws IOException {

        // Explicit local development exception
        if (LOCAL_DEMO_URL.equals(uri.toString()) ||
                "http://40.192.100.121:30081/actuator/health"
                        .equals(uri.toString())) {
            return;
        }

        // External targets must use HTTPS
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || uri.getFragment() != null
                || (uri.getPort() != -1
                    && uri.getPort() != 443)) {

            throw new IllegalArgumentException(
                    "Restricted monitoring URL"
            );
        }

        InetAddress[] addresses =
                InetAddress.getAllByName(uri.getHost());

        for (InetAddress address : addresses) {

            if (isRestrictedAddress(address)) {

                throw new IllegalArgumentException(
                        "Restricted network address"
                );
            }
        }
    }

    private boolean isRestrictedAddress(
            InetAddress address) {

        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {

            return true;
        }

        byte[] bytes = address.getAddress();

        if (bytes.length == 4) {

            int first = bytes[0] & 0xff;
            int second = bytes[1] & 0xff;

            return first == 0
                    || first >= 224
                    || (first == 100
                        && second >= 64
                        && second <= 127)
                    || (first == 198
                        && (second == 18 || second == 19));
        }

        if (bytes.length == 16) {

            int first = bytes[0] & 0xff;

            // Block IPv6 unique local addresses
            return (first & 0xfe) == 0xfc;
        }

        return true;
    }

    private long elapsedMilliseconds(long startTime) {

        return TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startTime
        );
    }

    private HealthCheckResult failure(
            long startTime, String message) {

        return new HealthCheckResult(

                HealthCheckStatus.DOWN,

                null,

                elapsedMilliseconds(startTime),

                message,

                Instant.now()
        );
    }
}
