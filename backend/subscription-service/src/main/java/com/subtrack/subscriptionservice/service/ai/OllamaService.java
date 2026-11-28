package com.subtrack.subscriptionservice.service.ai;

import com.subtrack.subscriptionservice.dto.ChatMessageDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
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
        return generateResponse(systemPrompt, userMessage, Collections.emptyList());
    }

    public String generateResponse(String systemPrompt, String userMessage, List<ChatMessageDto> history) {
        try {
            String url = ollamaBaseUrl + "/api/generate";

            StringBuilder promptBuilder = new StringBuilder();
            promptBuilder.append(systemPrompt).append("\n\n");

            // Append conversational history if present to maintain multi-turn context
            if (history != null && !history.isEmpty()) {
                promptBuilder.append("--- PREVIOUS CONVERSATION HISTORY ---\n");
                int start = Math.max(0, history.size() - 6);
                for (int i = start; i < history.size(); i++) {
                    ChatMessageDto h = history.get(i);
                    if (h != null && h.getText() != null) {
                        String sender = "user".equalsIgnoreCase(h.getSender()) ? "User" : "Assistant";
                        promptBuilder.append(sender).append(": ").append(h.getText()).append("\n");
                    }
                }
                promptBuilder.append("--- END OF HISTORY ---\n\n");
            }

            promptBuilder.append("Current User Question: ").append(userMessage).append("\nAnswer:\n");

            Map<String, Object> payload = new HashMap<>();
            payload.put("model", ollamaModel);
            payload.put("prompt", promptBuilder.toString());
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
