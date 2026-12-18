package com.pulsewatch.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "health_checks", indexes = {
        @Index(name = "idx_hc_monitor_time", columnList = "monitorId,checkedAt")
})
public class HealthCheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID monitorId;

    @Column(nullable = false, length = 20)
    private String status; // UP, DEGRADED, DOWN

    private Integer httpStatusCode;

    @Column(nullable = false)
    private long latencyMs;

    @Column(length = 300)
    private String errorMessage;

    @Column(nullable = false, updatable = false)
    private Instant checkedAt;

    @PrePersist
    void onCreate() {
        if (this.checkedAt == null) this.checkedAt = Instant.now();
    }

    public HealthCheckResult() {}

    public HealthCheckResult(UUID monitorId, String status, Integer httpStatusCode, long latencyMs, String errorMessage) {
        this.monitorId = monitorId;
        this.status = status;
        this.httpStatusCode = httpStatusCode;
        this.latencyMs = latencyMs;
        this.errorMessage = errorMessage;
        this.checkedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getMonitorId() { return monitorId; }
    public String getStatus() { return status; }
    public Integer getHttpStatusCode() { return httpStatusCode; }
    public long getLatencyMs() { return latencyMs; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCheckedAt() { return checkedAt; }
}
