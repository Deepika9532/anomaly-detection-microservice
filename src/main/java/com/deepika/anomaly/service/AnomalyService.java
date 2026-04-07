package com.deepika.anomaly.service;

import com.deepika.anomaly.model.ApiEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class AnomalyService {

    private static final Logger log = LoggerFactory.getLogger(AnomalyService.class);

    @Value("${ml.sidecar.url:http://localhost:5000}")
    private String sidecarUrl;

    @Value("${anomaly.threshold:-0.1}")
    private double threshold;

    private final RestTemplate restTemplate;

    public AnomalyService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Send event features to Python sidecar for Isolation Forest scoring.
     * Sidecar returns anomaly_score; negative scores indicate anomalies.
     */
    public ApiEvent scoreEvent(ApiEvent event) {
        try {
            Map<String, Object> payload = Map.of(
                "response_time_ms", event.getResponseTimeMs(),
                "status_code",      event.getStatusCode(),
                "endpoint",         event.getEndpoint(),
                "method",           event.getMethod()
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> result = restTemplate.postForObject(
                sidecarUrl + "/score", payload, Map.class
            );

            if (result != null) {
                double score = ((Number) result.get("anomaly_score")).doubleValue();
                boolean isAnomaly = score < threshold;
                event.setAnomalyScore(score);
                event.setAnomaly(isAnomaly);
                log.info("Event scored: endpoint={} score={} anomaly={}",
                         event.getEndpoint(), score, isAnomaly);
            }
        } catch (Exception e) {
            // Fail open — if sidecar is down, mark as non-anomalous
            log.warn("ML sidecar unavailable, defaulting to non-anomalous: {}", e.getMessage());
            event.setAnomaly(false);
            event.setAnomalyScore(0.0);
        }

        return event;
    }

    public void triggerAlert(ApiEvent event) {
        log.warn("🚨 ANOMALY DETECTED — endpoint={} score={} ip={} responseTime={}ms",
                 event.getEndpoint(), event.getAnomalyScore(),
                 event.getIpAddress(), event.getResponseTimeMs());
        // TODO: Integrate with PagerDuty / Slack webhook / email alert
    }

    public void retrain() {
        try {
            restTemplate.postForObject(sidecarUrl + "/retrain", null, Map.class);
            log.info("ML sidecar retrain triggered");
        } catch (Exception e) {
            log.error("Failed to trigger retrain: {}", e.getMessage());
        }
    }

    public double getThreshold() {
        return threshold;
    }
}
