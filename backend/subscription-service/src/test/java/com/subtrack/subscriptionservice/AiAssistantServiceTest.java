package com.subtrack.subscriptionservice;

import com.subtrack.subscriptionservice.dto.AiChatRequest;
import com.subtrack.subscriptionservice.dto.AiChatResponse;
import com.subtrack.subscriptionservice.dto.ChatMessageDto;
import com.subtrack.subscriptionservice.dto.PlanDto;
import com.subtrack.subscriptionservice.dto.SubscriptionResponse;
import com.subtrack.subscriptionservice.entity.Plan;
import com.subtrack.subscriptionservice.enums.SubscriptionStatus;
import com.subtrack.subscriptionservice.service.ai.AiAssistantService;
import com.subtrack.subscriptionservice.service.ai.AiContextService;
import com.subtrack.subscriptionservice.service.ai.OllamaService;
import com.subtrack.subscriptionservice.service.ai.RuleBasedAiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AiAssistantServiceTest {

    @Mock
    private AiContextService contextService;

    @Mock
    private OllamaService ollamaService;

    @Spy
    private RuleBasedAiService ruleBasedAiService = new RuleBasedAiService();

    @InjectMocks
    private AiAssistantService aiAssistantService;

    private Map<String, Object> sampleUserContext;
    private Map<String, Object> sampleAdminContext;
    private List<Plan> samplePlans;

    @BeforeEach
    void setUp() {
        // Sample Catalog Plans
        samplePlans = List.of(
                new Plan(1L, "Basic Monthly", "Essential subscription features", new BigDecimal("199.00"), 30, true),
                new Plan(2L, "Pro Quarterly", "Advanced management and alerts", new BigDecimal("499.00"), 90, true),
                new Plan(3L, "Enterprise Annual", "Complete enterprise tracking suite", new BigDecimal("1499.00"), 365, true)
        );

        // Setup User Context
        sampleUserContext = new HashMap<>();
        sampleUserContext.put("userId", 5L);
        sampleUserContext.put("role", "USER");
        sampleUserContext.put("email", "john@subtrack.com");
        sampleUserContext.put("availablePlans", samplePlans);

        PlanDto plan = new PlanDto(2L, "Pro Quarterly", "Advanced management", new BigDecimal("499.00"), 90, true);
        SubscriptionResponse sub = new SubscriptionResponse(10L, 5L, plan,
                LocalDateTime.now().minusDays(10),
                LocalDateTime.now().plusDays(80),
                SubscriptionStatus.ACTIVE,
                LocalDateTime.now(), LocalDateTime.now(), null);

        sampleUserContext.put("userSubscriptions", List.of(sub));
        sampleUserContext.put("activeSubscriptions", List.of(sub));
        sampleUserContext.put("nearestExpiry", sub);
        sampleUserContext.put("totalSpent", new BigDecimal("499.00"));
        sampleUserContext.put("unreadNotificationsCount", 1L);

        // Setup Admin Context
        sampleAdminContext = new HashMap<>(sampleUserContext);
        sampleAdminContext.put("role", "ADMIN");
        sampleAdminContext.put("systemTotalSubscriptions", 25L);
        sampleAdminContext.put("systemActiveSubscriptions", 18L);
        sampleAdminContext.put("systemExpiredSubscriptions", 5L);
        sampleAdminContext.put("systemCancelledSubscriptions", 2L);
        sampleAdminContext.put("systemTotalUsers", 14);
        sampleAdminContext.put("systemTotalRevenue", new BigDecimal("12450.00"));
        sampleAdminContext.put("systemRetentionRate", "72.0%");
        sampleAdminContext.put("systemArpu", new BigDecimal("889.29"));
    }

    @Test
    @DisplayName("User asks for active subscriptions - returns live subscription data")
    void testUserActiveSubscriptions() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null); // Ollama offline

        AiChatRequest request = new AiChatRequest("What are my active subscriptions?", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Pro Quarterly"));
        assertTrue(response.getReply().contains("ACTIVE"));
        assertEquals("Rule-Based Assistant (Microservices Live Data)", response.getAiEngine());
        assertEquals(1, response.getMetadata().get("activeSubscriptionsCount"));
    }

    @Test
    @DisplayName("RBAC Protection: User inquiring admin metrics is restricted")
    void testRbacProtectionForUser() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("Show me all users and total revenue", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Access Restricted"));
        assertTrue(response.getReply().contains("Administrator credentials"));
    }

    @Test
    @DisplayName("Admin asks for system revenue - returns financial report")
    void testAdminRevenueInquiry() {
        when(contextService.gatherLiveContext(eq(1L), eq("ADMIN"), any())).thenReturn(sampleAdminContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("What is total platform revenue?", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(1L, "ADMIN", "admin@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("12450.00"));
        assertTrue(response.getReply().contains("Gross Platform Revenue"));
    }

    @Test
    @DisplayName("Follow-Up Context: User asks when it expires using history")
    void testContextualFollowUp() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        List<ChatMessageDto> history = List.of(
                new ChatMessageDto("user", "What are my subscriptions?"),
                new ChatMessageDto("assistant", "You have an active subscription: Pro Quarterly.")
        );

        AiChatRequest request = new AiChatRequest("When does it expire and how do I renew it?", history);
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Expiry"));
        assertTrue(response.getReply().contains("Pro Quarterly"));
    }

    @Test
    @DisplayName("Plan Comparison: User asks which plan offers the best value")
    void testPlanComparison() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("Which plan offers the best value?", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Plan Comparison"));
        assertTrue(response.getReply().contains("Enterprise Annual"));
        assertTrue(response.getReply().contains("Recommendation"));
    }

    @Test
    @DisplayName("Spending Summary: User inquires about total lifetime spend")
    void testUserTotalSpendingQuery() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("How much have I spent in total?", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Total Lifetime Spend"));
        assertTrue(response.getReply().contains("499.00"));
    }

    @Test
    @DisplayName("Ollama online - uses Ollama model response")
    void testOllamaResponseWhenOnline() {
        when(contextService.gatherLiveContext(any(), any(), any())).thenReturn(sampleUserContext);
        when(contextService.buildPromptContext(any())).thenReturn("Context Prompt");
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn("Hello! Based on your SubTrack records, your Pro Quarterly plan is active.");
        when(ollamaService.getOllamaModel()).thenReturn("llama3");

        AiChatRequest request = new AiChatRequest("Hello", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertEquals("Hello! Based on your SubTrack records, your Pro Quarterly plan is active.", response.getReply());
        assertEquals("Ollama (llama3)", response.getAiEngine());
    }

    @Test
    @DisplayName("Natural Conversation: User asks 'How are you?'")
    void testNaturalHowAreYou() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("Hello! How are you doing today?", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("doing wonderful") || response.getReply().contains("thank you for asking"));
    }

    @Test
    @DisplayName("Natural Conversation: User expresses gratitude 'Thank you!'")
    void testNaturalGratitude() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("Thank you so much for your help!", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("welcome") || response.getReply().contains("pleasure"));
    }

    @Test
    @DisplayName("Natural Conversation: User says goodbye")
    void testNaturalFarewell() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("Goodbye, have a great day!", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Goodbye") || response.getReply().contains("Take care"));
    }

    @Test
    @DisplayName("Natural Conversation: Hybrid query with greeting and subscriptions")
    void testHybridGreetingWithSubscriptions() {
        when(contextService.gatherLiveContext(eq(5L), eq("USER"), any())).thenReturn(sampleUserContext);
        when(ollamaService.generateResponse(any(), any(), any())).thenReturn(null);

        AiChatRequest request = new AiChatRequest("Good morning! What are my active subscriptions?", Collections.emptyList());
        AiChatResponse response = aiAssistantService.processChat(5L, "USER", "john@subtrack.com", request);

        assertNotNull(response);
        assertTrue(response.getReply().contains("Good morning"));
        assertTrue(response.getReply().contains("Pro Quarterly"));
    }
}
