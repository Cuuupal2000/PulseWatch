package com.pulsewatch.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webhook_deliveries")
public class WebhookDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID monitorId;

    @Column(nullable = false, length = 100)
    private String monitorName;

    @Column(nullable = false, length = 300)
    private String webhookUrl;

    @Column(nullable = false, length = 40)
    private String eventType;

    @Column(nullable = false, length = 80)
    private String hmacSignature;

    @Column(nullable = false, length = 20)
    private String deliveryStatus; // DELIVERED, FAILED

    private Integer responseCode;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public WebhookDelivery() {}

    public WebhookDelivery(
            UUID monitorId,
            String monitorName,
            String webhookUrl,
            String eventType,
            String hmacSignature,
            String deliveryStatus,
            Integer responseCode
    ) {
        this.monitorId = monitorId;
        this.monitorName = monitorName;
        this.webhookUrl = webhookUrl;
        this.eventType = eventType;
        this.hmacSignature = hmacSignature;
        this.deliveryStatus = deliveryStatus;
        this.responseCode = responseCode;
    }

    public UUID getId() { return id; }
    public UUID getMonitorId() { return monitorId; }
    public String getMonitorName() { return monitorName; }
    public String getWebhookUrl() { return webhookUrl; }
    public String getEventType() { return eventType; }
    public String getHmacSignature() { return hmacSignature; }
    public String getDeliveryStatus() { return deliveryStatus; }
    public Integer getResponseCode() { return responseCode; }
    public Instant getCreatedAt() { return createdAt; }
}
