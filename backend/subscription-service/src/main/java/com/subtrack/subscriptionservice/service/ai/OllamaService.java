package com.subtrack.subscriptionservice.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Service
public class OllamaService {

    private static final Logger logger = LoggerFactory.getLogger(OllamaService.class);

    private final RestTemplate restTemplate;

    @Value("${ai.ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl;

    @Value("${ai.ollama.model:llama3}")
    private String ollamaModel;

    @Value("${ai.ollama.timeout-ms:4000}")
    private int timeoutMs;

    public OllamaService(RestTemplateBuilder restTemplateBuilder) {
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(2500))
                .setReadTimeout(Duration.ofMillis(5000))
                .build();
    }

    public boolean isAvailable() {
        try {
            ResponseEntity<String> response = restTemplate.getForEntity(ollamaBaseUrl + "/api/tags", String.class);
            return response.getStatusCode() == HttpStatus.OK;
        } catch (Exception e) {
            return false;
        }
    }

    public String generateResponse(String systemPrompt, String userMessage) {
        try {
            String url = ollamaBaseUrl + "/api/generate";

            Map<String, Object> payload = new HashMap<>();
            payload.put("model", ollamaModel);
            payload.put("prompt", systemPrompt + "\nUser Question: " + userMessage + "\nAnswer:\n");
            payload.put("stream", false);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

            logger.info("Dispatching query to Ollama at {} with model {}", url, ollamaModel);
            @SuppressWarnings("unchecked")
            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                Object respObj = response.getBody().get("response");
                if (respObj != null) {
                    return respObj.toString().trim();
                }
            }
        } catch (Exception e) {
            logger.info("Ollama is not reachable ({}). Using intelligent Rule-Based AI Engine fallback.", e.getMessage());
        }
        return null;
    }

    public String getOllamaModel() {
        return ollamaModel;
    }

    public String getOllamaBaseUrl() {
        return ollamaBaseUrl;
    }
}
