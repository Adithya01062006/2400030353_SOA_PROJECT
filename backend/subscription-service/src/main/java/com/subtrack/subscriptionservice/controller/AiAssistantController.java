package com.subtrack.subscriptionservice.controller;

import com.subtrack.subscriptionservice.dto.AiChatRequest;
import com.subtrack.subscriptionservice.dto.AiChatResponse;
import com.subtrack.subscriptionservice.service.ai.AiAssistantService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiAssistantController {

    private final AiAssistantService aiAssistantService;

    @Autowired
    public AiAssistantController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @RequestHeader(value = "X-User-Role", defaultValue = "USER") String role,
            @RequestHeader(value = "X-User-Email", required = false) String email,
            @Valid @RequestBody AiChatRequest request) {

        AiChatResponse response = aiAssistantService.processChat(userId, role, email, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(aiAssistantService.getAiStatus());
    }
}
