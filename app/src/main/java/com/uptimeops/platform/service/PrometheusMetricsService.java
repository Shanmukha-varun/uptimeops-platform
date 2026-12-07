
package com.uptimeops.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PrometheusMetricsService {

    private final String prometheusUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient client;

    public PrometheusMetricsService(

            @Value("${uptimeops.prometheus.url:http://40.192.100.121:30090}")
            String prometheusUrl,

            ObjectMapper objectMapper) {

        this.prometheusUrl =
                prometheusUrl.replaceAll("/+$", "");

        this.objectMapper = objectMapper;

        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public Map<String, Object> getMetrics(
            String applicationName,
            String namespace) {

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put("application", applicationName);
        result.put("source", "Prometheus");
        result.put("checkedAt", Instant.now());

        try {

            List<String> instances =
                    discoverInstances(
                            applicationName,
                            namespace);

            result.put("instances", instances);

            if (instances.isEmpty()) {

                result.put("available", false);

                result.put("message",
                        "No matching Prometheus targets found");

                return result;
            }

            String pattern = instances.stream()
                    .map(instance ->
                        instance.replace(".", "\\."))
                    .reduce((a, b) -> a + "|" + b)
                    .orElse("");

            String selector =
                    "job=\"kubernetes-pods\",instance=~\""
                    + pattern.replace("\\", "\\\\")
                    + "\"";

            String healthySelector =
                    "{" + selector + "}";

            Map<String, Double> metrics =
                    new LinkedHashMap<>();

            metrics.put(
                    "scrapeHealth",
                    query("min(up" + healthySelector + ")")
            );

            metrics.put(
                    "cpuPercent",
                    query("avg(process_cpu_usage"
                            + healthySelector + ") * 100")
            );

            metrics.put(
                    "heapMemoryMiB",
                    query("sum(jvm_memory_used_bytes{"
                            + selector
                            + ",area=\"heap\"}) / 1048576")
            );

            metrics.put(
                    "requestsPerSecond",
                    query("sum(rate(http_server_requests_seconds_count"
                            + healthySelector + "[5m]))")
            );

            metrics.put(
                    "averageLatencyMs",
                    query(
                        "1000 * sum(rate(http_server_requests_seconds_sum"
                        + healthySelector + "[5m]))"
                        + " / sum(rate(http_server_requests_seconds_count"
                        + healthySelector + "[5m]))"
                    )
            );

            metrics.put(
                    "activeJvmThreads",
                    query("sum(jvm_threads_live_threads"
                            + healthySelector + ")")
            );

            result.put("available",
                    metrics.values().stream()
                        .anyMatch(value -> value != null));

            result.put("metrics", metrics);

            result.put("message",
                    "Latest application-specific metric samples");

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            result.put("available", false);
            result.put("message", "Metrics request interrupted");

        } catch (Exception exception) {

            result.put("available", false);

            result.put("message",
                    "Prometheus metrics are currently unavailable");
        }

        return result;
    }

    private List<String> discoverInstances(
            String applicationName,
            String namespace) throws Exception {

        JsonNode response = request(
                "/api/v1/targets?state=active");

        List<String> instances = new ArrayList<>();

        for (JsonNode target :
                response.path("data").path("activeTargets")) {

            JsonNode discovered =
                    target.path("discoveredLabels");

            String app = discovered.path(
                    "__meta_kubernetes_pod_label_app")
                    .asText();

            String targetNamespace = discovered.path(
                    "__meta_kubernetes_namespace")
                    .asText();

            String managedBy = discovered.path(
                    "__meta_kubernetes_pod_label_managed_by")
                    .asText();

            String instance = target.path("labels")
                    .path("instance").asText();

            String job = target.path("labels")
                    .path("job").asText();

            if (applicationName.equals(app)
                    && namespace.equals(targetNamespace)
                    && "uptimeops".equals(managedBy)
                    && "kubernetes-pods".equals(job)
                    && instance.matches(
                        "[0-9.]+:[0-9]+")) {

                instances.add(instance);
            }
        }

        return instances.stream().distinct().toList();
    }

    private Double query(String expression)
            throws Exception {

        String encoded = URLEncoder.encode(
                expression,
                StandardCharsets.UTF_8);

        JsonNode response =
                request("/api/v1/query?query=" + encoded);

        JsonNode values =
                response.path("data").path("result");

        if (!values.isArray() || values.isEmpty()) {
            return null;
        }

        String rawValue = values.get(0)
                .path("value").path(1).asText();

        try {

            double value = Double.parseDouble(rawValue);

            return Double.isFinite(value)
                    ? value
                    : null;

        } catch (NumberFormatException exception) {

            return null;
        }
    }

    private JsonNode request(String path)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(prometheusUrl + path))
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build();

        HttpResponse<String> response =
                client.send(
                        request,
                        HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {

            throw new IllegalStateException(
                    "Prometheus request failed");
        }

        JsonNode json =
                objectMapper.readTree(response.body());

        if (!"success".equals(
                json.path("status").asText())) {

            throw new IllegalStateException(
                    "Prometheus query failed");
        }

        return json;
    }
}
