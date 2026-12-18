package com.pulsewatch.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsewatch.domain.Monitor;
import com.pulsewatch.domain.WebhookDelivery;
import com.pulsewatch.repository.WebhookDeliveryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class WebhookService {

    private final WebhookDeliveryRepository deliveryRepo;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String webhookSecret;

    public WebhookService(
            WebhookDeliveryRepository deliveryRepo,
            ObjectMapper objectMapper,
            @Value("${pulsewatch.webhook-secret:pulsewatch-hmac-dev-secret-2026}") String webhookSecret
    ) {
        this.deliveryRepo = deliveryRepo;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    }

    public void dispatchAlert(Monitor monitor, String eventType, String summary) {
        if (monitor.getWebhookUrl() == null || monitor.getWebhookUrl().isBlank()) {
            return;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("event", eventType);
            payload.put("monitorId", monitor.getId().toString());
            payload.put("monitorName", monitor.getName());
            payload.put("url", monitor.getUrl());
            payload.put("status", monitor.getStatus());
            payload.put("latencyMs", monitor.getLastLatencyMs());
            payload.put("summary", summary);
            payload.put("timestamp", Instant.now().toString());

            String json = objectMapper.writeValueAsString(payload);
            String signature = "sha256=" + hmacSha256(json, webhookSecret);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(monitor.getWebhookUrl()))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("X-PulseWatch-Event", eventType)
                    .header("X-PulseWatch-Signature", signature)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<Void> res = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            boolean ok = res.statusCode() >= 200 && res.statusCode() < 300;
            deliveryRepo.save(new WebhookDelivery(
                    monitor.getId(),
                    monitor.getName(),
                    monitor.getWebhookUrl(),
                    eventType,
                    signature,
                    ok ? "DELIVERED" : "FAILED",
                    res.statusCode()
            ));
        } catch (Exception ex) {
            deliveryRepo.save(new WebhookDelivery(
                    monitor.getId(),
                    monitor.getName(),
                    monitor.getWebhookUrl(),
                    eventType,
                    "sha256=error",
                    "FAILED",
                    null
            ));
        }
    }

    private String hmacSha256(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
