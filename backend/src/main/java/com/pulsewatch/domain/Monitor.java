package com.pulsewatch.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "monitors")
public class Monitor {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 300)
    private String url;

    @Column(nullable = false)
    private int expectedStatus = 200;

    @Column(nullable = false)
    private long degradedThresholdMs = 900;

    @Column(nullable = false, length = 20)
    private String status = "PENDING"; // UP, DEGRADED, DOWN, PENDING

    private Long lastLatencyMs;
    private Integer lastStatusCode;
    private Instant lastCheckedAt;

    @Column(length = 300)
    private String webhookUrl;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Monitor() {}

    public Monitor(String name, String url, int expectedStatus, long degradedThresholdMs, String webhookUrl) {
        this.name = name;
        this.url = url;
        this.expectedStatus = expectedStatus > 0 ? expectedStatus : 200;
        this.degradedThresholdMs = degradedThresholdMs > 0 ? degradedThresholdMs : 900;
        this.webhookUrl = (webhookUrl != null && !webhookUrl.isBlank()) ? webhookUrl.trim() : null;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public int getExpectedStatus() { return expectedStatus; }
    public long getDegradedThresholdMs() { return degradedThresholdMs; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getLastLatencyMs() { return lastLatencyMs; }
    public void setLastLatencyMs(Long lastLatencyMs) { this.lastLatencyMs = lastLatencyMs; }
    public Integer getLastStatusCode() { return lastStatusCode; }
    public void setLastStatusCode(Integer lastStatusCode) { this.lastStatusCode = lastStatusCode; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(Instant lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
    public String getWebhookUrl() { return webhookUrl; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
