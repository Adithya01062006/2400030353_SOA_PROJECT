package com.subtrack.subscriptionservice.service.ai;

import com.subtrack.subscriptionservice.dto.AiChatRequest;
import com.subtrack.subscriptionservice.dto.AiChatResponse;
import com.subtrack.subscriptionservice.dto.ChatMessageDto;
import com.subtrack.subscriptionservice.dto.SubscriptionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AiAssistantService {

    private static final Logger logger = LoggerFactory.getLogger(AiAssistantService.class);

    private final AiContextService contextService;
    private final OllamaService ollamaService;
    private final RuleBasedAiService ruleBasedAiService;

    @Autowired
    public AiAssistantService(
            AiContextService contextService,
            OllamaService ollamaService,
            RuleBasedAiService ruleBasedAiService) {
        this.contextService = contextService;
        this.ollamaService = ollamaService;
        this.ruleBasedAiService = ruleBasedAiService;
    }

    public AiChatResponse processChat(Long userId, String role, String email, AiChatRequest request) {
        String userMessage = request.getMessage();
        List<ChatMessageDto> history = request.getHistory() != null ? request.getHistory() : Collections.emptyList();
        logger.info("Processing AI Chat query for user #{} [{}] (History turns: {}): {}", userId, role, history.size(), userMessage);

        // 1. Gather live contextual data from microservices
        Map<String, Object> liveContext = contextService.gatherLiveContext(userId, role, email);

        String replyText = null;
        String aiEngineUsed = null;

        // 2. Try Ollama Local AI Model first if available
        try {
            String promptContext = contextService.buildPromptContext(liveContext);
            replyText = ollamaService.generateResponse(promptContext, userMessage, history);
            if (replyText != null && !replyText.isBlank()) {
                aiEngineUsed = "Ollama (" + ollamaService.getOllamaModel() + ")";
            }
        } catch (Exception e) {
            logger.warn("Ollama query failed: {}. Falling back to Rule-Based AI Engine.", e.getMessage());
        }

        // 3. Seamless Rule-Based Fallback if Ollama is absent or returned null
        if (replyText == null || replyText.isBlank()) {
            replyText = ruleBasedAiService.generateResponse(userId, role, userMessage, liveContext, history);
            aiEngineUsed = "Rule-Based Assistant (Microservices Live Data)";
        }

        // 4. Build smart role-specific follow-up suggestions
        List<String> suggestions = buildSuggestions(role);

        // 5. Build metadata snapshot
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("role", role);
        metadata.put("userId", userId);
        metadata.put("aiEngine", aiEngineUsed);

        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) liveContext.get("activeSubscriptions");
        metadata.put("activeSubscriptionsCount", activeSubs != null ? activeSubs.size() : 0);
        metadata.put("totalSpent", liveContext.get("totalSpent"));
        metadata.put("unreadAlerts", liveContext.get("unreadNotificationsCount"));

        if ("ADMIN".equalsIgnoreCase(role)) {
            metadata.put("systemTotalUsers", liveContext.get("systemTotalUsers"));
            metadata.put("systemTotalRevenue", liveContext.get("systemTotalRevenue"));
            metadata.put("systemTotalSubscriptions", liveContext.get("systemTotalSubscriptions"));
            metadata.put("systemRetentionRate", liveContext.get("systemRetentionRate"));
            metadata.put("systemArpu", liveContext.get("systemArpu"));
        }

        return new AiChatResponse(replyText, aiEngineUsed, suggestions, metadata);
    }

    private List<String> buildSuggestions(String role) {
        if ("ADMIN".equalsIgnoreCase(role)) {
            return List.of(
                    "How many users are registered?",
                    "Show platform revenue report",
                    "Subscription health breakdown",
                    "Which plan offers the best value?",
                    "Recent system broadcasts"
            );
        } else {
            return List.of(
                    "What are my active subscriptions?",
                    "When is my next renewal date?",
                    "Which plan offers the best value?",
                    "Show my payment invoices",
                    "How do I cancel or renew?"
            );
        }
    }

    public Map<String, Object> getAiStatus() {
        Map<String, Object> status = new HashMap<>();
        boolean ollamaOnline = ollamaService.isAvailable();
        status.put("ollamaOnline", ollamaOnline);
        status.put("ollamaBaseUrl", ollamaService.getOllamaBaseUrl());
        status.put("ollamaModel", ollamaService.getOllamaModel());
        status.put("activeEngine", ollamaOnline ? "Ollama (" + ollamaService.getOllamaModel() + ")" : "Rule-Based Assistant (Microservices Live Data)");
        status.put("fallbackEngine", "Rule-Based Microservice NLP (Active & Always Available)");
        return status;
    }
}
