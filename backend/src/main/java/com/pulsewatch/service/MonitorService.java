package com.pulsewatch.service;

import com.pulsewatch.domain.HealthCheckResult;
import com.pulsewatch.domain.Incident;
import com.pulsewatch.domain.Monitor;
import com.pulsewatch.repository.HealthCheckRepository;
import com.pulsewatch.repository.IncidentRepository;
import com.pulsewatch.repository.MonitorRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class MonitorService {

    private final MonitorRepository monitorRepo;
    private final HealthCheckRepository checkRepo;
    private final IncidentRepository incidentRepo;
    private final WebhookService webhookService;
    private final HttpClient httpClient;

    public MonitorService(
            MonitorRepository monitorRepo,
            HealthCheckRepository checkRepo,
            IncidentRepository incidentRepo,
            WebhookService webhookService
    ) {
        this.monitorRepo = monitorRepo;
        this.checkRepo = checkRepo;
        this.incidentRepo = incidentRepo;
        this.webhookService = webhookService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @PostConstruct
    void seedDefaultMonitors() {
        if (monitorRepo.count() == 0) {
            monitorRepo.saveAll(List.of(
                    new Monitor("GitHub API", "https://api.github.com", 200, 900, null),
                    new Monitor("Cloudflare Edge", "https://1.1.1.1", 200, 700, null),
                    new Monitor("Google Search", "https://www.google.com", 200, 800, null),
                    new Monitor("JSONPlaceholder API", "https://jsonplaceholder.typicode.com/posts/1", 200, 900, null)
            ));
        }
    }

    @Scheduled(initialDelay = 2000, fixedDelayString = "${pulsewatch.check-interval-ms:30000}")
    public void runScheduledHealthChecks() {
        List<Monitor> activeMonitors = monitorRepo.findByActiveTrue();
        activeMonitors.parallelStream().forEach(m -> checkMonitor(m.getId()));
    }

    @Transactional
    public Monitor createMonitor(String name, String rawUrl, int expectedStatus, long degradedThresholdMs, String webhookUrl) {
        String normalizedUrl = rawUrl.trim();
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            normalizedUrl = "https://" + normalizedUrl;
        }
        Monitor saved = monitorRepo.save(new Monitor(name.trim(), normalizedUrl, expectedStatus, degradedThresholdMs, webhookUrl));
        checkMonitor(saved.getId());
        return monitorRepo.findById(saved.getId()).orElse(saved);
    }

    @Transactional
    public void deleteMonitor(UUID id) {
        checkRepo.deleteByMonitorId(id);
        incidentRepo.deleteByMonitorId(id);
        monitorRepo.deleteById(id);
    }

    @Transactional
    public HealthCheckResult checkMonitor(UUID monitorId) {
        Monitor monitor = monitorRepo.findById(monitorId).orElse(null);
        if (monitor == null) return null;

        String previousStatus = monitor.getStatus();
        long start = System.currentTimeMillis();
        String newStatus;
        Integer httpCode = null;
        String errorMessage = null;

        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(monitor.getUrl()))
                    .timeout(Duration.ofSeconds(7))
                    .header("User-Agent", "PulseWatch-UptimeMonitor/1.0")
                    .GET()
                    .build();
            HttpResponse<Void> res = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            long latency = System.currentTimeMillis() - start;
            httpCode = res.statusCode();

            if (httpCode >= 500 || (monitor.getExpectedStatus() > 0 && httpCode != monitor.getExpectedStatus() && httpCode >= 400)) {
                newStatus = "DOWN";
                errorMessage = "Unexpected HTTP " + httpCode;
            } else if (latency > monitor.getDegradedThresholdMs()) {
                newStatus = "DEGRADED";
                errorMessage = "High latency (" + latency + "ms > " + monitor.getDegradedThresholdMs() + "ms)";
            } else {
                newStatus = "UP";
            }

            monitor.setStatus(newStatus);
            monitor.setLastLatencyMs(latency);
            monitor.setLastStatusCode(httpCode);
            monitor.setLastCheckedAt(Instant.now());
            monitorRepo.save(monitor);

            HealthCheckResult saved = checkRepo.save(new HealthCheckResult(monitor.getId(), newStatus, httpCode, latency, errorMessage));
            handleStateTransition(monitor, previousStatus, newStatus, errorMessage);
            return saved;
        } catch (Exception ex) {
            long latency = System.currentTimeMillis() - start;
            newStatus = "DOWN";
            errorMessage = ex.getClass().getSimpleName() + ": " + (ex.getMessage() != null ? ex.getMessage() : "Unreachable");

            monitor.setStatus(newStatus);
            monitor.setLastLatencyMs(latency);
            monitor.setLastStatusCode(null);
            monitor.setLastCheckedAt(Instant.now());
            monitorRepo.save(monitor);

            HealthCheckResult saved = checkRepo.save(new HealthCheckResult(monitor.getId(), newStatus, null, latency, errorMessage));
            handleStateTransition(monitor, previousStatus, newStatus, errorMessage);
            return saved;
        }
    }

    private void handleStateTransition(Monitor monitor, String prev, String curr, String reason) {
        if ("UP".equals(curr)) {
            incidentRepo.findFirstByMonitorIdAndStatusOrderByStartedAtDesc(monitor.getId(), "OPEN")
                    .ifPresent(inc -> {
                        inc.setStatus("RESOLVED");
                        inc.setResolvedAt(Instant.now());
                        incidentRepo.save(inc);
                        webhookService.dispatchAlert(monitor, "MONITOR_RECOVERED", monitor.getName() + " has recovered and is now UP.");
                    });
        } else if (!curr.equals(prev)) {
            Optional<Incident> open = incidentRepo.findFirstByMonitorIdAndStatusOrderByStartedAtDesc(monitor.getId(), "OPEN");
            if (open.isEmpty()) {
                String summary = reason != null ? reason : (monitor.getName() + " transitioned to " + curr);
                incidentRepo.save(new Incident(monitor.getId(), monitor.getName(), curr, summary));
                webhookService.dispatchAlert(monitor, "DOWN".equals(curr) ? "MONITOR_DOWN" : "MONITOR_DEGRADED", summary);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<MonitorView> getAllMonitorViews() {
        return monitorRepo.findAllByOrderByCreatedAtAsc().stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public List<HealthCheckResult> getChecksForMonitor(UUID monitorId) {
        List<HealthCheckResult> recent = new ArrayList<>(checkRepo.findTop30ByMonitorIdOrderByCheckedAtDesc(monitorId));
        Collections.reverse(recent);
        return recent;
    }

    private MonitorView toView(Monitor m) {
        List<HealthCheckResult> recent = new ArrayList<>(checkRepo.findTop30ByMonitorIdOrderByCheckedAtDesc(m.getId()));
        Collections.reverse(recent);

        long upCount = recent.stream().filter(c -> !"DOWN".equals(c.getStatus())).count();
        double uptimePct = recent.isEmpty() ? 100.0 : Math.round((upCount * 10000.0) / recent.size()) / 100.0;
        long avgLatency = recent.isEmpty()
                ? (m.getLastLatencyMs() != null ? m.getLastLatencyMs() : 0)
                : Math.round(recent.stream().mapToLong(HealthCheckResult::getLatencyMs).average().orElse(0));

        List<UptimeBar> bars = recent.stream()
                .map(c -> new UptimeBar(c.getStatus(), c.getLatencyMs(), c.getHttpStatusCode(), c.getCheckedAt()))
                .toList();

        return new MonitorView(
                m.getId(),
                m.getName(),
                m.getUrl(),
                m.getStatus(),
                m.getLastLatencyMs(),
                m.getLastStatusCode(),
                avgLatency,
                uptimePct,
                m.getDegradedThresholdMs(),
                m.getWebhookUrl() != null && !m.getWebhookUrl().isBlank(),
                m.getLastCheckedAt(),
                bars
        );
    }

    public record UptimeBar(String status, long latencyMs, Integer httpStatusCode, Instant checkedAt) {}

    public record MonitorView(
            UUID id,
            String name,
            String url,
            String status,
            Long lastLatencyMs,
            Integer lastStatusCode,
            long avgLatencyMs,
            double uptimePercent,
            long degradedThresholdMs,
            boolean webhookConfigured,
            Instant lastCheckedAt,
            List<UptimeBar> recentBars
    ) {}
}
