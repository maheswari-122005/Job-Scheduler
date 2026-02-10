package com.example.jobscheduler.service;

import com.example.jobscheduler.entity.JobInstance;
import com.example.jobscheduler.repository.JobInstanceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Simple polling consumer for QueueMock get_url (pop endpoint).
 *
 * Important: If you push jobs to QueueMock (queue.url = post_url), you need a
 * consumer that pops
 * messages and executes the job. This service provides that consumer.
 */
@Service
public class QueueMockConsumerService {

    private static final Logger logger = Logger.getLogger(QueueMockConsumerService.class.getName());

    private final boolean enabled;
    private final QueueService queueService;
    private final JobInstanceRepository jobInstanceRepository;
    private final JobExecutionService jobExecutionService;
    private final RestTemplate restTemplate;
    private volatile boolean missingPopUrlLogged;

    public QueueMockConsumerService(
            @Value("${queue.mock.consumer.enabled:false}") boolean enabled,
            QueueService queueService,
            JobInstanceRepository jobInstanceRepository,
            JobExecutionService jobExecutionService,
            RestTemplateBuilder restTemplateBuilder) {
        this.enabled = enabled;
        this.queueService = queueService;
        this.jobInstanceRepository = jobInstanceRepository;
        this.jobExecutionService = jobExecutionService;
        this.restTemplate = restTemplateBuilder.build();
    }

    @Scheduled(fixedDelayString = "${queue.mock.consumer.pollDelayMs:2000}")
    public void pollOnce() {
        if (!enabled) {
            return;
        }

        String popUrl = queueService.getEffectivePopUrl();
        if (!StringUtils.hasText(popUrl)) {
            if (!missingPopUrlLogged) {
                logger.warning(
                        "QueueMock consumer enabled but pop URL is not configured. Set queue.mock.popUrl or enable auto-create with a valid API token.");
                missingPopUrlLogged = true;
            }
            return;
        }

        try {
            @SuppressWarnings("unchecked")
            ResponseEntity<Map<String, Object>> response = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>) restTemplate
                    .getForEntity(popUrl, Map.class);

            if (response.getStatusCode() == HttpStatus.NO_CONTENT || response.getStatusCode() == HttpStatus.NOT_FOUND) {
                // Assume "no messages" or "empty queue" behavior
                return;
            }

            if (!response.getStatusCode().is2xxSuccessful()) {
                logger.warning("QueueMock pop returned status: " + response.getStatusCode());
                return;
            }

            Map<String, Object> body = response.getBody();
            if (body == null || body.isEmpty()) {
                return;
            }

            Long jobInstanceId = extractJobInstanceId(body);
            if (jobInstanceId == null) {
                // Silence warning if body is just {message=null} which indicates empty queue
                if (body.size() == 1 && body.containsKey("message") && body.get("message") == null) {
                    return;
                }
                logger.warning("QueueMock message missing jobInstanceId. Body: " + body);
                return;
            }

            Optional<JobInstance> instanceOpt = jobInstanceRepository.findById(jobInstanceId);
            if (instanceOpt.isEmpty()) {
                logger.warning("Popped jobInstanceId not found in DB: " + jobInstanceId);
                return;
            }

            JobInstance instance = instanceOpt.get();
            jobExecutionService.executeJob(instance.getJobDefinition(), instance.getInputPayload(), instance);
        } catch (RestClientException e) {
            logger.warning("QueueMock pop failed: " + e.getMessage());
        } catch (Exception e) {
            logger.warning("QueueMock consumer error: " + e.getMessage());
        }
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    private static Long extractJobInstanceId(Map<String, Object> body) {
        // 1. Try direct access
        Long id = coerceLong(body.get("jobInstanceId"));
        if (id != null)
            return id;

        // 2. Try "payload"
        Object payload = body.get("payload");
        Long payloadId = extractFromNested(payload);
        if (payloadId != null)
            return payloadId;

        // 3. Try "message"
        Object message = body.get("message");
        Long messageId = extractFromNested(message);
        if (messageId != null)
            return messageId;

        return null;
    }

    private static Long extractFromNested(Object node) {
        if (node == null)
            return null;

        Map<?, ?> map = null;
        if (node instanceof Map) {
            map = (Map<?, ?>) node;
        } else if (node instanceof String) {
            try {
                // Attempt to parse string as JSON
                map = objectMapper.readValue((String) node, Map.class);
            } catch (Exception e) {
                // Not a JSON string or couldn't parse
                return null;
            }
        }

        if (map != null) {
            // Check for jobInstanceId directly in this node
            Long id = coerceLong(map.get("jobInstanceId"));
            if (id != null)
                return id;

            // Check for nested "payload" (e.g. message -> payload -> jobInstanceId)
            Object innerPayload = map.get("payload");

            // Avoid infinite recursion if payload points to itself or something similar,
            // but for now 1 level recursion is enough as per original code logic
            // The original code handled: message -> payload -> jobInstanceId
            // So we should check if innerPayload has jobInstanceId
            return extractFromNested(innerPayload);
        }
        return null;
    }

    private static Long coerceLong(Object val) {//convert everything to long
        if (val == null)
            return null;
        if (val instanceof Long l)
            return l;
        if (val instanceof Integer i)
            return i.longValue();
        try {
            return Long.valueOf(val.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
