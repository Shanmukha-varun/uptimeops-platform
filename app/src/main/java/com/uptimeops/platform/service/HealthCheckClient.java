
package com.uptimeops.platform.service;

import com.uptimeops.platform.config.ApplicationPolicy;
import com.uptimeops.platform.config.PublicWebsitePolicy;
import com.uptimeops.platform.dto.HealthCheckResult;
import com.uptimeops.platform.enums.HealthCheckStatus;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.core5.util.Timeout;
import org.apache.hc.core5.io.CloseMode;

import jakarta.annotation.PreDestroy;

import javax.net.ssl.SSLException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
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

    private final HttpClient trustedClient;
    private final CloseableHttpClient publicClient;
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

        // Client for explicitly approved DemoShop endpoints
        this.trustedClient = HttpClient.newBuilder()
                .connectTimeout(
                        Duration.ofMillis(connectTimeout))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        // Secure DNS resolver for external public websites
        var dnsResolver = new SystemDefaultDnsResolver() {

            @Override
            public InetAddress[] resolve(String host)
                    throws UnknownHostException {

                return PublicWebsitePolicy
                        .resolvePublicAddresses(host);
            }
        };

        var connectionManager =
                PoolingHttpClientConnectionManagerBuilder.create()
                        .setDnsResolver(dnsResolver)
                        .setMaxConnTotal(10)
                        .setMaxConnPerRoute(2)
                        .build();

        var requestConfig = RequestConfig.custom()

                .setConnectTimeout(
                        Timeout.ofMilliseconds(connectTimeout))

                .setConnectionRequestTimeout(
                        Timeout.ofMilliseconds(connectTimeout))

                .setResponseTimeout(
                        Timeout.ofMilliseconds(requestTimeout))

                .build();

        this.publicClient = HttpClients.custom()

                .setConnectionManager(connectionManager)

                .setDefaultRequestConfig(requestConfig)

                .disableRedirectHandling()

                .disableAutomaticRetries()

                .disableCookieManagement()

                .disableContentCompression()

                .setConnectionReuseStrategy(
                        (request, response, context) -> false)

                .build();
    }

    // Perform an application health check
    public HealthCheckResult check(String healthUrl)
            throws InterruptedException {

        applicationPolicy.validateHealthUrl(healthUrl);

        long startTime = System.nanoTime();

        try {

            int statusCode;

            // Monitor approved local and managed applications
            if (isTrustedEndpoint(healthUrl)
                    && applicationPolicy
                            .isApprovedHealthUrl(healthUrl)) {

                HttpRequest request = HttpRequest
                        .newBuilder(URI.create(healthUrl))
                        .timeout(requestTimeout)
                        .header(
                                "User-Agent",
                                "UptimeOps-Monitor/1.0")
                        .GET()
                        .build();

                statusCode = trustedClient.send(
                        request,
                        HttpResponse.BodyHandlers.discarding()
                ).statusCode();

            } else {

                // Monitor validated public HTTPS websites
                URI uri =
                        PublicWebsitePolicy.validateUrl(healthUrl);

                HttpGet request = new HttpGet(uri);

                request.setHeader(
                        "User-Agent",
                        "UptimeOps-Monitor/1.0");

                // Read actual HTTP status without downloading
                // the entire website response body
                var response = publicClient.execute(request);

                try {

                    statusCode = response.getCode();

                } finally {

                    response.close(CloseMode.IMMEDIATE);
                }
            }

            boolean healthy =
                    statusCode >= 200 && statusCode < 300;

            return new HealthCheckResult(

                    healthy
                            ? HealthCheckStatus.UP
                            : HealthCheckStatus.DOWN,

                    statusCode,

                    elapsedMilliseconds(startTime),

                    describeHttpStatus(statusCode),

                    Instant.now()
            );

        } catch (UnknownHostException exception) {

            return failure(
                    startTime,
                    "DNS resolution failed or restricted destination");

        } catch (SSLException exception) {

            return failure(
                    startTime,
                    "SSL/TLS certificate or handshake failure");

        } catch (HttpTimeoutException |
                 SocketTimeoutException exception) {

            return failure(
                    startTime,
                    "Connection or response timed out");

        } catch (ConnectException exception) {

            return failure(
                    startTime,
                    "Connection refused or server unreachable");

        } catch (IOException exception) {

            return failure(
                    startTime,
                    "Network communication failed");

        } catch (IllegalArgumentException exception) {

            return failure(
                    startTime,
                    "Invalid or restricted monitoring target");
        }
    }

    // Generate understandable HTTP failure descriptions
    private String describeHttpStatus(int code) {

        if (code >= 200 && code < 300) {

            return "Health check successful";
        }

        if (code >= 300 && code < 400) {

            return "HTTP " + code
                    + ": Redirect detected. Use the final HTTPS URL.";
        }

        return switch (code) {

            case 400 ->
                "HTTP 400: Server rejected the request.";

            case 401 ->
                "HTTP 401: Authentication required.";

            case 403 ->
                "HTTP 403: Access denied or automated requests blocked.";

            case 404 ->
                "HTTP 404: Requested endpoint not found.";

            case 405 ->
                "HTTP 405: Request method not allowed.";

            case 408 ->
                "HTTP 408: Server request timeout.";

            case 429 ->
                "HTTP 429: Request rate limit exceeded.";

            case 500 ->
                "HTTP 500: Internal server error.";

            case 502 ->
                "HTTP 502: Upstream server returned an invalid response.";

            case 503 ->
                "HTTP 503: Service temporarily unavailable.";

            case 504 ->
                "HTTP 504: Upstream server timed out.";

            default ->
                "Health check failed: HTTP " + code;
        };
    }

    // Preserve approved DemoShop monitoring endpoints
    private boolean isTrustedEndpoint(String url) {

        return "http://127.0.0.1:8082/actuator/health".equals(url)

                || "http://40.192.100.121:30081/actuator/health"
                        .equals(url);
    }

    // Calculate elapsed response time in milliseconds
    private long elapsedMilliseconds(long startTime) {

        return TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startTime);
    }

    // Create a failed health check result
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

    // Release HTTP client resources during shutdown
    @PreDestroy
    public void close() throws IOException {

        publicClient.close();
    }
}
