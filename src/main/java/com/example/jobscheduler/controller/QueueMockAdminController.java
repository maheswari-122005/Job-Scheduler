package com.example.jobscheduler.controller;

import com.example.jobscheduler.service.QueueMockClient;
import com.example.jobscheduler.service.QueueService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Convenience endpoints to verify QueueMock integration from this service.
 * This does NOT replace QueueMock itself; it just helps manage config/runtime wiring.
 */
@RestController
@RequestMapping("/api/queue-mock")
public class QueueMockAdminController {

    private final QueueMockClient queueMockClient;
    private final QueueService queueService;

    public QueueMockAdminController(QueueMockClient queueMockClient, QueueService queueService) {
        this.queueMockClient = queueMockClient;
        this.queueService = queueService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of(
                "integrated", queueService.isIntegrated(),
                "queueUrl", queueService.getEffectiveQueueUrl()
        ));
    }

    /**
     * Creates a QueueMock queue via Admin API, then immediately starts using its post_url for pushes.
     *
     * Body: {"name":"my-new-queue"}
     */
    @PostMapping("/queues")
    public ResponseEntity<QueueMockClient.QueueMockCreateQueueResponse> createQueue(@RequestBody Map<String, Object> body) {
        Object nameObj = body != null ? body.get("name") : null;
        String name = nameObj != null ? nameObj.toString() : "jobscheduler-queue";

        QueueMockClient.QueueMockCreateQueueResponse created = queueMockClient.createQueue(name);
        if (created != null && created.postUrl() != null && !created.postUrl().trim().isEmpty()) {
            queueService.overrideQueueMockUrls(created.postUrl(), created.getUrl());
        }
        return ResponseEntity.ok(created);
    }
}

