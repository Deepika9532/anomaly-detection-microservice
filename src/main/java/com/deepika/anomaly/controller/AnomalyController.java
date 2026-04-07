package com.deepika.anomaly.controller;

import com.deepika.anomaly.model.ApiEvent;
import com.deepika.anomaly.service.AnomalyService;
import com.deepika.anomaly.service.EventService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AnomalyController {

    private final AnomalyService anomalyService;
    private final EventService eventService;

    public AnomalyController(AnomalyService anomalyService, EventService eventService) {
        this.anomalyService = anomalyService;
        this.eventService = eventService;
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "ok",
            "service", "anomaly-detection-microservice",
            "version", "1.0.0"
        ));
    }

    /**
     * Submit a new API event for anomaly scoring.
     * Called internally by other microservices or an API gateway interceptor.
     */
    @PostMapping("/events")
    public ResponseEntity<ApiEvent> submitEvent(@RequestBody ApiEvent event) {
        ApiEvent scored = anomalyService.scoreEvent(event);
        eventService.save(scored);

        if (scored.isAnomaly()) {
            anomalyService.triggerAlert(scored);
        }

        return ResponseEntity.ok(scored);
    }

    /**
     * Get all recent events.
     */
    @GetMapping("/events")
    public ResponseEntity<List<ApiEvent>> getEvents(
        @RequestParam(defaultValue = "100") int limit
    ) {
        return ResponseEntity.ok(eventService.getRecent(limit));
    }

    /**
     * Get only anomalous events.
     */
    @GetMapping("/events/anomalies")
    public ResponseEntity<List<ApiEvent>> getAnomalies() {
        return ResponseEntity.ok(eventService.getAnomalies());
    }

    /**
     * Get anomaly statistics summary.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        long total = eventService.countTotal();
        long anomalies = eventService.countAnomalies();
        double rate = total > 0 ? (double) anomalies / total * 100 : 0;

        return ResponseEntity.ok(Map.of(
            "total_events", total,
            "anomaly_count", anomalies,
            "anomaly_rate_pct", Math.round(rate * 100.0) / 100.0,
            "ml_model", "IsolationForest (Python sidecar)",
            "threshold", anomalyService.getThreshold()
        ));
    }

    /**
     * Retrain the ML model on demand.
     */
    @PostMapping("/model/retrain")
    public ResponseEntity<Map<String, String>> retrain() {
        anomalyService.retrain();
        return ResponseEntity.ok(Map.of(
            "status", "retraining_triggered",
            "message", "ML sidecar retraining initiated"
        ));
    }
}
