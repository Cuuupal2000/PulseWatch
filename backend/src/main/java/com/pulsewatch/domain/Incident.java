package com.pulsewatch.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID monitorId;

    @Column(nullable = false, length = 100)
    private String monitorName;

    @Column(nullable = false, length = 20)
    private String status = "OPEN"; // OPEN, RESOLVED

    @Column(nullable = false, length = 20)
    private String severity; // DEGRADED, DOWN

    @Column(nullable = false, length = 400)
    private String summary;

    @Column(nullable = false, updatable = false)
    private Instant startedAt;

    private Instant resolvedAt;

    @PrePersist
    void onCreate() {
        this.startedAt = Instant.now();
    }

    public Incident() {}

    public Incident(UUID monitorId, String monitorName, String severity, String summary) {
        this.monitorId = monitorId;
        this.monitorName = monitorName;
        this.severity = severity;
        this.summary = summary;
        this.status = "OPEN";
    }

    public UUID getId() { return id; }
    public UUID getMonitorId() { return monitorId; }
    public String getMonitorName() { return monitorName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSeverity() { return severity; }
    public String getSummary() { return summary; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}
