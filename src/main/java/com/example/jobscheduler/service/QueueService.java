package com.example.jobscheduler.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.logging.Logger;

@Service
public class QueueService {

    private static final Logger logger = Logger.getLogger(QueueService.class.getName());

    private final boolean autoCreateQueue;
    private final String autoCreateQueueName;
    private final QueueMockClient queueMockClient;
    private final RestTemplate restTemplate;

    private volatile String effectiveQueueUrl;
    private volatile String effectivePopUrl;

    public QueueService(
            @Value("${queue.url:disabled}") String configuredQueueUrl,
            @Value("${queue.mock.autoCreate:false}") boolean autoCreateQueue,
            @Value("${queue.mock.queueName:jobscheduler-queue}") String autoCreateQueueName,
            @Value("${queue.mock.popUrl:}") String configuredPopUrl,
            QueueMockClient queueMockClient) {
        this.autoCreateQueue = autoCreateQueue;
        this.autoCreateQueueName = autoCreateQueueName;
        this.queueMockClient = queueMockClient;
        this.restTemplate = new RestTemplate();
        this.effectiveQueueUrl = configuredQueueUrl;
        this.effectivePopUrl = configuredPopUrl;
    }


    @PostConstruct
public void init() {
    if (!isIntegratedWithUrl(this.effectiveQueueUrl) && this.autoCreateQueue) {
        try {
            QueueMockClient.QueueMockCreateQueueResponse created = this.queueMockClient.createQueue(this.autoCreateQueueName);
            if (created != null && StringUtils.hasText(created.postUrl())) {
                this.effectiveQueueUrl = created.postUrl();
                this.effectivePopUrl = created.getUrl();
                logger.info("QueueMock queue created. Using post_url: " + this.effectiveQueueUrl);
            } else {
                logger.warning("QueueMock createQueue returned empty post_url. Queue remains disabled.");
            }
        } catch (Exception e) {
            logger.warning("Failed to auto-create QueueMock queue: " + e.getMessage() + ". Attempting to fetch existing queue...");
            try {
                QueueMockClient.QueueMockCreateQueueResponse existing = this.queueMockClient.getQueue(this.autoCreateQueueName);
                if (existing != null && StringUtils.hasText(existing.postUrl())) {
                    this.effectiveQueueUrl = existing.postUrl();
                    this.effectivePopUrl = existing.getUrl();
                    logger.info("QueueMock queue found. Using post_url: " + this.effectiveQueueUrl);
                } else {
                    logger.warning("QueueMock getQueue returned empty or null. Queue remains disabled.");
                }
            } catch (Exception ex) {
                logger.severe("Failed to fetch existing QueueMock queue: " + ex.getMessage());
            }
        }
    }

    // ✅ New addition: set pop URL if queue exists but pop URL is missing
    if (isIntegratedWithUrl(this.effectiveQueueUrl) && !StringUtils.hasText(this.effectivePopUrl)) {
        try {
            QueueMockClient.QueueMockCreateQueueResponse existing = this.queueMockClient.getQueue(this.autoCreateQueueName);
            if (existing != null && StringUtils.hasText(existing.getUrl())) {
                this.effectivePopUrl = existing.getUrl();
                logger.info("Pop URL dynamically set from existing queue: " + this.effectivePopUrl);
            }
        } catch (Exception e) {
            logger.warning("Failed to fetch pop URL for existing queue: " + e.getMessage());
        }
    }
}


    public boolean isIntegrated() {
        return isIntegratedWithUrl(effectiveQueueUrl);
    }

    // ✅ Corrected push() method
    public boolean push(Long jobInstanceId) {
        if (!isIntegrated()) {
            logger.warning("Queue integration is disabled; skipping push for jobInstanceId=" + jobInstanceId);
            return false;
        }

        Map<String, Object> payload = Map.of("payload", Map.of("jobInstanceId", jobInstanceId));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);

        try {
            logger.info("Pushing job instance " + jobInstanceId + " to queue: " + effectiveQueueUrl);
            ResponseEntity<Void> response = restTemplate.postForEntity(effectiveQueueUrl, request, Void.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                logger.info("Successfully pushed jobInstanceId=" + jobInstanceId);
                return true;
            }
            logger.severe("Queue push returned non-2xx status: " + response.getStatusCode());
            return false;
        } catch (RestClientException e) {
            logger.severe("Failed to push to queue: " + e.getMessage());
            return false;
        }
    }

    public String getEffectiveQueueUrl() {
        return effectiveQueueUrl;
    }

    public String getEffectivePopUrl() {
        return effectivePopUrl;
    }

    public void overrideQueueUrl(String newQueueUrl) {
        if (!isIntegratedWithUrl(newQueueUrl)) {
            throw new IllegalArgumentException("Invalid queue URL");
        }
        this.effectiveQueueUrl = newQueueUrl;
        logger.info("Queue URL overridden at runtime. New queue URL: " + this.effectiveQueueUrl);
    }

    public void overrideQueueMockUrls(String newPostUrl, String newPopUrl) {
        overrideQueueUrl(newPostUrl);
        if (StringUtils.hasText(newPopUrl)) {
            this.effectivePopUrl = newPopUrl.trim();
            logger.info("Queue pop URL set at runtime. New pop URL: " + this.effectivePopUrl);
        }
    }

    private static boolean isIntegratedWithUrl(String url) {
        return StringUtils.hasText(url) && !"disabled".equalsIgnoreCase(url.trim());
    }
}
