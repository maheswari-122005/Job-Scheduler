package com.example.jobscheduler.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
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

/**
 * Minimal client for QueueMock Admin API.
 *
 * Docs example:
 * POST https://queuemock.onrender.com/api/queues
 * Authorization: Bearer <token>
 * Body: {"name":"my-new-queue"}
 */
@Service
public class QueueMockClient {

    private static final Logger logger = Logger.getLogger(QueueMockClient.class.getName());

    private final RestTemplate restTemplate;
    private final String apiBaseUrl;
    private final String apiToken;

    public QueueMockClient(
            RestTemplateBuilder restTemplateBuilder,
            @Value("${queue.mock.apiBaseUrl:https://queuemock.onrender.com}") String apiBaseUrl,
            @Value("${queue.mock.token:}") String apiToken) {
        this.restTemplate = restTemplateBuilder.build();
        this.apiBaseUrl = stripTrailingSlash(apiBaseUrl);
        this.apiToken = apiToken;
    }

    public QueueMockCreateQueueResponse createQueue(String name) {
        if (!StringUtils.hasText(apiToken)) {
            throw new IllegalStateException("QueueMock API token missing. Set QUEUE_MOCK_API_TOKEN.");
        }
        if (!StringUtils.hasText(name)) {
            throw new IllegalArgumentException("Queue name is required");
        }

        String url = apiBaseUrl + "/api/queues";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(apiToken.trim());
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, String>> entity = new HttpEntity<>(Map.of("name", name), headers);

        try {
            ResponseEntity<QueueMockCreateQueueResponse> response = restTemplate.postForEntity(url, entity,
                    QueueMockCreateQueueResponse.class);

            QueueMockCreateQueueResponse body = response.getBody();
            if (body == null) {
                throw new IllegalStateException("QueueMock returned empty response body");
            }
            return body;
        } catch (RestClientException e) {
            logger.warning("QueueMock createQueue failed: " + e.getMessage());
            throw e;
        }
    }

    private static String stripTrailingSlash(String s) {
        if (!StringUtils.hasText(s))
            return "";
        String trimmed = s.trim();
        while (trimmed.endsWith("/"))
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        return trimmed;
    }

    public QueueMockCreateQueueResponse getQueue(String name) {
        if (!StringUtils.hasText(apiToken)) {
            throw new IllegalStateException("QueueMock API token missing. Set QUEUE_MOCK_API_TOKEN.");
        }
        String url = apiBaseUrl + "/api/queues";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(apiToken.trim());
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            // Need to fetch list and find by name
            ResponseEntity<QueueMockCreateQueueResponse[]> response = restTemplate.exchange(url,
                    org.springframework.http.HttpMethod.GET, entity, QueueMockCreateQueueResponse[].class);

            if (response.getBody() != null) {
                for (QueueMockCreateQueueResponse q : response.getBody()) {
                    if (name.equals(q.name())) {
                        return q;
                    }
                }
            }
            return null;
        } catch (RestClientException e) {
            logger.warning("QueueMock getQueues failed: " + e.getMessage());
            return null;
        }
    }

    public record QueueMockCreateQueueResponse(
            @JsonProperty("id") String id, // Added ID field
            @JsonProperty("name") String name, // Added name field
            @JsonProperty("post_url") String postUrl,
            @JsonProperty("get_url") String getUrl) {
    }
}
