package com.pulsewatch.controller;

import com.pulsewatch.domain.HealthCheckResult;
import com.pulsewatch.domain.Incident;
import com.pulsewatch.domain.Monitor;
import com.pulsewatch.domain.WebhookDelivery;
import com.pulsewatch.repository.IncidentRepository;
import com.pulsewatch.repository.WebhookDeliveryRepository;
import com.pulsewatch.service.MonitorService;
import com.pulsewatch.service.MonitorService.MonitorView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PulseWatchController {

    private final MonitorService monitorService;
    private final IncidentRepository incidentRepo;
    private final WebhookDeliveryRepository webhookRepo;

    public PulseWatchController(
            MonitorService monitorService,
            IncidentRepository incidentRepo,
            WebhookDeliveryRepository webhookRepo
    ) {
        this.monitorService = monitorService;
        this.incidentRepo = incidentRepo;
        this.webhookRepo = webhookRepo;
    }

    public record CreateMonitorRequest(
            @NotBlank String name,
            @NotBlank String url,
            Integer expectedStatus,
            Long degradedThresholdMs,
            String webhookUrl
    ) {}

    @GetMapping("/monitors")
    public List<MonitorView> getMonitors() {
        return monitorService.getAllMonitorViews();
    }

    @PostMapping("/monitors")
    public ResponseEntity<Monitor> createMonitor(@Valid @RequestBody CreateMonitorRequest req) {
        Monitor created = monitorService.createMonitor(
                req.name(),
                req.url(),
                req.expectedStatus() != null ? req.expectedStatus() : 200,
                req.degradedThresholdMs() != null ? req.degradedThresholdMs() : 900L,
                req.webhookUrl()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/monitors/{id}/check")
    public ResponseEntity<HealthCheckResult> checkNow(@PathVariable UUID id) {
        HealthCheckResult result = monitorService.checkMonitor(id);
        return result != null ? ResponseEntity.ok(result) : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/monitors/{id}")
    public ResponseEntity<Void> deleteMonitor(@PathVariable UUID id) {
        monitorService.deleteMonitor(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/monitors/{id}/checks")
    public List<HealthCheckResult> getChecks(@PathVariable UUID id) {
        return monitorService.getChecksForMonitor(id);
    }

    @GetMapping("/incidents")
    public List<Incident> getIncidents() {
        return incidentRepo.findTop30ByOrderByStartedAtDesc();
    }

    @GetMapping("/webhooks")
    public List<WebhookDelivery> getWebhooks() {
        return webhookRepo.findTop25ByOrderByCreatedAtDesc();
    }

    @GetMapping("/status")
    public Map<String, Object> publicStatusPage() {
        List<MonitorView> monitors = monitorService.getAllMonitorViews();
        List<Incident> incidents = incidentRepo.findTop30ByOrderByStartedAtDesc();

        long downCount = monitors.stream().filter(m -> "DOWN".equals(m.status())).count();
        long degradedCount = monitors.stream().filter(m -> "DEGRADED".equals(m.status())).count();
        String overall = downCount > 0 ? "MAJOR_OUTAGE" : degradedCount > 0 ? "PARTIAL_DEGRADATION" : "ALL_OPERATIONAL";

        double avgUptime = monitors.isEmpty()
                ? 100.0
                : Math.round(monitors.stream().mapToDouble(MonitorView::uptimePercent).average().orElse(100.0) * 100.0) / 100.0;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("overallStatus", overall);
        payload.put("averageUptimePercent", avgUptime);
        payload.put("totalMonitors", monitors.size());
        payload.put("downCount", downCount);
        payload.put("degradedCount", degradedCount);
        payload.put("updatedAt", Instant.now().toString());
        payload.put("monitors", monitors);
        payload.put("incidents", incidents);
        return payload;
    }
}
