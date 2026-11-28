package com.subtrack.subscriptionservice.service.ai;

import com.subtrack.subscriptionservice.client.NotificationClient;
import com.subtrack.subscriptionservice.client.PaymentClient;
import com.subtrack.subscriptionservice.client.UserClient;
import com.subtrack.subscriptionservice.dto.PaymentResponse;
import com.subtrack.subscriptionservice.dto.SubscriptionResponse;
import com.subtrack.subscriptionservice.entity.Plan;
import com.subtrack.subscriptionservice.enums.SubscriptionStatus;
import com.subtrack.subscriptionservice.repository.PlanRepository;
import com.subtrack.subscriptionservice.service.SubscriptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AiContextService {

    private static final Logger logger = LoggerFactory.getLogger(AiContextService.class);

    private final SubscriptionService subscriptionService;
    private final PlanRepository planRepository;
    private final PaymentClient paymentClient;
    private final UserClient userClient;
    private final NotificationClient notificationClient;

    @Autowired
    public AiContextService(
            SubscriptionService subscriptionService,
            PlanRepository planRepository,
            PaymentClient paymentClient,
            UserClient userClient,
            NotificationClient notificationClient) {
        this.subscriptionService = subscriptionService;
        this.planRepository = planRepository;
        this.paymentClient = paymentClient;
        this.userClient = userClient;
        this.notificationClient = notificationClient;
    }

    public Map<String, Object> gatherLiveContext(Long userId, String role, String email) {
        Map<String, Object> ctx = new HashMap<>();
        ctx.put("userId", userId);
        ctx.put("role", role);
        ctx.put("email", email != null ? email : "unknown");

        // Extract or fetch friendly user name
        String userName = null;
        if (userId != null) {
            try {
                Map<String, Object> uInfo = userClient.getUserById(userId);
                if (uInfo != null && uInfo.get("name") != null) {
                    userName = (String) uInfo.get("name");
                }
            } catch (Exception e) {
                logger.debug("Could not fetch user name for #{}: {}", userId, e.getMessage());
            }
        }
        if (userName == null || userName.isBlank()) {
            if (email != null && email.contains("@")) {
                String prefix = email.substring(0, email.indexOf('@'));
                userName = Character.toUpperCase(prefix.charAt(0)) + prefix.substring(1);
            } else {
                userName = "there";
            }
        }
        ctx.put("userName", userName);

        // 1. Available Plans (Universal)
        List<Plan> activePlans = planRepository.findByActiveTrue();
        ctx.put("availablePlans", activePlans != null ? activePlans : Collections.emptyList());

        // 2. User-specific Context (Strict RBAC isolation)
        if (userId != null) {
            List<SubscriptionResponse> userSubs = Collections.emptyList();
            try {
                userSubs = subscriptionService.getSubscriptionsByUserId(userId);
            } catch (Exception e) {
                logger.warn("Could not fetch user subscriptions for AI context: {}", e.getMessage());
            }
            ctx.put("userSubscriptions", userSubs != null ? userSubs : Collections.emptyList());

            // Active, Expired, Cancelled categorization
            List<SubscriptionResponse> activeSubs = (userSubs != null) ? userSubs.stream()
                    .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE)
                    .toList() : Collections.emptyList();
            ctx.put("activeSubscriptions", activeSubs);

            List<SubscriptionResponse> expiredSubs = (userSubs != null) ? userSubs.stream()
                    .filter(s -> s.getStatus() == SubscriptionStatus.EXPIRED)
                    .toList() : Collections.emptyList();
            ctx.put("expiredSubscriptions", expiredSubs);

            List<SubscriptionResponse> cancelledSubs = (userSubs != null) ? userSubs.stream()
                    .filter(s -> s.getStatus() == SubscriptionStatus.CANCELLED)
                    .toList() : Collections.emptyList();
            ctx.put("cancelledSubscriptions", cancelledSubs);

            SubscriptionResponse nearestExpiry = activeSubs.stream()
                    .min(Comparator.comparing(SubscriptionResponse::getExpiryDate))
                    .orElse(null);
            ctx.put("nearestExpiry", nearestExpiry);

            // Fetch user payments/invoices safely via Feign
            try {
                List<PaymentResponse> payments = paymentClient.getPaymentsByUserId(userId);
                ctx.put("userPayments", payments != null ? payments : Collections.emptyList());

                BigDecimal totalSpent = (payments != null) ? payments.stream()
                        .filter(p -> "SUCCESS".equalsIgnoreCase(p.getStatus()))
                        .map(PaymentResponse::getAmount)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add) : BigDecimal.ZERO;
                ctx.put("totalSpent", totalSpent);
            } catch (Exception e) {
                logger.warn("Could not fetch user payments for AI context: {}", e.getMessage());
                ctx.put("userPayments", Collections.emptyList());
                ctx.put("totalSpent", BigDecimal.ZERO);
            }

            // Fetch user notifications safely
            try {
                List<Map<String, Object>> notifs = notificationClient.getNotificationsByUserId(userId);
                ctx.put("userNotifications", notifs != null ? notifs : Collections.emptyList());
                Map<String, Long> unread = notificationClient.getUnreadCount(userId);
                ctx.put("unreadNotificationsCount", unread != null && unread.containsKey("unreadCount") ? unread.get("unreadCount") : 0L);
            } catch (Exception e) {
                logger.warn("Could not fetch notifications for AI context: {}", e.getMessage());
                ctx.put("userNotifications", Collections.emptyList());
                ctx.put("unreadNotificationsCount", 0L);
            }
        }

        // 3. Admin-only System Context
        if ("ADMIN".equalsIgnoreCase(role)) {
            List<SubscriptionResponse> allSubs = Collections.emptyList();
            try {
                allSubs = subscriptionService.getAllSubscriptions();
            } catch (Exception e) {
                logger.warn("Could not fetch all subscriptions for Admin AI context: {}", e.getMessage());
            }

            long totalSubs = allSubs != null ? allSubs.size() : 0;
            long activeCount = (allSubs != null) ? allSubs.stream().filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE).count() : 0;
            long expiredCount = (allSubs != null) ? allSubs.stream().filter(s -> s.getStatus() == SubscriptionStatus.EXPIRED).count() : 0;
            long cancelledCount = (allSubs != null) ? allSubs.stream().filter(s -> s.getStatus() == SubscriptionStatus.CANCELLED).count() : 0;

            ctx.put("systemTotalSubscriptions", totalSubs);
            ctx.put("systemActiveSubscriptions", activeCount);
            ctx.put("systemExpiredSubscriptions", expiredCount);
            ctx.put("systemCancelledSubscriptions", cancelledCount);

            double retentionRate = totalSubs > 0 ? ((double) activeCount / totalSubs) * 100.0 : 0.0;
            ctx.put("systemRetentionRate", String.format("%.1f%%", retentionRate));

            // Fetch all users safely
            try {
                List<Map<String, Object>> users = userClient.getAllUsers();
                ctx.put("systemUsers", users != null ? users : Collections.emptyList());
                int userCount = users != null ? users.size() : 0;
                ctx.put("systemTotalUsers", userCount);

                long adminAccounts = (users != null) ? users.stream().filter(u -> "ADMIN".equalsIgnoreCase((String) u.get("role"))).count() : 0;
                ctx.put("systemAdminUsersCount", adminAccounts);
                ctx.put("systemCustomerUsersCount", userCount - adminAccounts);
            } catch (Exception e) {
                logger.warn("Could not fetch system users for Admin AI context: {}", e.getMessage());
                ctx.put("systemUsers", Collections.emptyList());
                ctx.put("systemTotalUsers", 0);
                ctx.put("systemAdminUsersCount", 0L);
                ctx.put("systemCustomerUsersCount", 0L);
            }

            // Fetch all system payments/revenue safely
            try {
                List<PaymentResponse> allPayments = paymentClient.getAllPayments();
                ctx.put("systemAllPayments", allPayments != null ? allPayments : Collections.emptyList());
                BigDecimal totalRevenue = (allPayments != null) ? allPayments.stream()
                        .filter(p -> "SUCCESS".equalsIgnoreCase(p.getStatus()))
                        .map(PaymentResponse::getAmount)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add) : BigDecimal.ZERO;
                ctx.put("systemTotalRevenue", totalRevenue);

                int totalTxns = allPayments != null ? allPayments.size() : 0;
                ctx.put("systemTotalTransactions", totalTxns);

                int userCount = (int) ctx.getOrDefault("systemTotalUsers", 0);
                BigDecimal arpu = (userCount > 0 && totalRevenue.compareTo(BigDecimal.ZERO) > 0)
                        ? totalRevenue.divide(BigDecimal.valueOf(userCount), 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                ctx.put("systemArpu", arpu);
            } catch (Exception e) {
                logger.warn("Could not fetch system payments for Admin AI context: {}", e.getMessage());
                ctx.put("systemAllPayments", Collections.emptyList());
                ctx.put("systemTotalRevenue", BigDecimal.ZERO);
                ctx.put("systemTotalTransactions", 0);
                ctx.put("systemArpu", BigDecimal.ZERO);
            }
        }

        return ctx;
    }

    public String buildPromptContext(Map<String, Object> ctx) {
        StringBuilder sb = new StringBuilder();
        String role = (String) ctx.get("role");
        Long userId = (Long) ctx.get("userId");
        String email = (String) ctx.get("email");
        String userName = (String) ctx.getOrDefault("userName", "there");

        sb.append("You are SubTrack AI, an intelligent, empathetic, friendly, and professional Subscription & Recurring Revenue Assistant.\n");
        sb.append("Current Session: User ID=").append(userId).append(", Name=").append(userName).append(", Email=").append(email).append(", Role=").append(role).append("\n");
        sb.append("Current System Time: ").append(LocalDateTime.now()).append("\n\n");

        sb.append("--- NATURAL CONVERSATIONAL & CORE GUIDELINES ---\n");
        sb.append("1. Natural Conversation: Respond warmly to greetings ('Hi', 'Hello', 'Good morning'), personal inquiries ('How are you?'), gratitude ('Thank you!'), and goodbyes ('Goodbye'). Address the user as '").append(userName).append("' when appropriate.\n");
        sb.append("2. Accuracy & Anti-Hallucination: Base all subscription, invoice, user, and financial answers STRICTLY on the real-time context data below. NEVER invent non-existent plans, prices, invoices, or records.\n");
        sb.append("3. Conversational Transitions: If the user pairs small talk with a question (e.g. 'Good morning! What are my active subscriptions?'), warmly greet them and immediately present the verified data.\n");
        sb.append("4. Unavailable Data: If a requested record is empty (e.g. no subscriptions, no invoices), state that clearly and courteously rather than making up answers.\n");
        sb.append("5. Conversation Context: If the user asks follow-up questions referencing 'it', 'this', 'that plan', or 'my renewal', resolve the reference using conversation history and active subscription records.\n");
        sb.append("6. Structure & Formatting: Use clear Markdown with headings (###), bullet points, bold highlights, and clean markdown tables for invoices and plan comparisons.\n");
        sb.append("7. Currency: Always format currency with the Indian Rupee symbol (₹), e.g., ₹199, ₹499.00.\n");
        sb.append("8. Security & Privacy: If a regular USER inquires about system-wide revenue or other users, politely inform them that access is restricted to Administrator (ADMIN) accounts.\n\n");

        sb.append("--- AVAILABLE PUBLIC PLANS IN CATALOG ---\n");
        @SuppressWarnings("unchecked")
        List<Plan> plans = (List<Plan>) ctx.get("availablePlans");
        if (plans != null && !plans.isEmpty()) {
            for (Plan p : plans) {
                BigDecimal dailyCost = (p.getDurationDays() > 0 && p.getPrice() != null)
                        ? p.getPrice().divide(BigDecimal.valueOf(p.getDurationDays()), 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                sb.append(String.format("- Plan ID %d: %s | Price: ₹%s for %d days (~₹%s/day) | %s\n",
                        p.getId(), p.getName(), p.getPrice(), p.getDurationDays(), dailyCost, p.getDescription()));
            }
        } else {
            sb.append("No active catalog plans configured in system.\n");
        }
        sb.append("\n");

        sb.append("--- USER'S SUBSCRIPTIONS ---\n");
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> userSubs = (List<SubscriptionResponse>) ctx.get("userSubscriptions");
        if (userSubs != null && !userSubs.isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            for (SubscriptionResponse s : userSubs) {
                long daysLeft = ChronoUnit.DAYS.between(now, s.getExpiryDate());
                String urgency = (s.getStatus() == SubscriptionStatus.ACTIVE)
                        ? (daysLeft <= 5 ? "🚨 URGENT" : (daysLeft <= 15 ? "⚠️ EXPIRING SOON" : "🟢 ACTIVE"))
                        : s.getStatus().name();
                String planName = s.getPlan() != null ? s.getPlan().getName() : "Subscription #" + s.getId();
                sb.append(String.format("- Subscription #%d: Plan '%s' | Status: %s (%s) | Start: %s | Expiry: %s (%d days left)\n",
                        s.getId(), planName, s.getStatus(), urgency, s.getStartDate(), s.getExpiryDate(), daysLeft));
            }
        } else {
            sb.append("User has 0 subscriptions registered in SubTrack.\n");
        }
        sb.append("\n");

        sb.append("--- USER'S PAYMENT & INVOICE RECORDS ---\n");
        @SuppressWarnings("unchecked")
        List<PaymentResponse> payments = (List<PaymentResponse>) ctx.get("userPayments");
        BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");
        sb.append("Total Successful Spend: ₹").append(totalSpent != null ? totalSpent : BigDecimal.ZERO).append("\n");
        if (payments != null && !payments.isEmpty()) {
            for (PaymentResponse p : payments) {
                sb.append(String.format("- Invoice INV-%d | Txn: %s | ₹%s | Status: %s | Date: %s\n",
                        p.getPaymentId(), p.getTransactionReference(), p.getAmount(), p.getStatus(), p.getPaymentDate()));
            }
        } else {
            sb.append("No payment transactions recorded for this user.\n");
        }
        sb.append("\n");

        Long unreadNotifs = (Long) ctx.get("unreadNotificationsCount");
        sb.append("Unread Notification Alerts: ").append(unreadNotifs != null ? unreadNotifs : 0).append("\n\n");

        if ("ADMIN".equalsIgnoreCase(role)) {
            sb.append("--- AUTHORIZED ADMIN PLATFORM METRICS ---\n");
            sb.append("Total Platform Subscriptions: ").append(ctx.get("systemTotalSubscriptions")).append("\n");
            sb.append("Active Subscriptions: ").append(ctx.get("systemActiveSubscriptions")).append("\n");
            sb.append("Expired Subscriptions: ").append(ctx.get("systemExpiredSubscriptions")).append("\n");
            sb.append("Cancelled Subscriptions: ").append(ctx.get("systemCancelledSubscriptions")).append("\n");
            sb.append("Platform Retention Rate: ").append(ctx.get("systemRetentionRate")).append("\n");
            sb.append("Total Registered Users: ").append(ctx.get("systemTotalUsers")).append("\n");
            sb.append("Customer Accounts: ").append(ctx.get("systemCustomerUsersCount")).append(", Admins: ").append(ctx.get("systemAdminUsersCount")).append("\n");
            sb.append("Total Gross Revenue: ₹").append(ctx.get("systemTotalRevenue")).append("\n");
            sb.append("Total Transactions: ").append(ctx.get("systemTotalTransactions")).append("\n");
            sb.append("Average Revenue Per User (ARPU): ₹").append(ctx.get("systemArpu")).append("\n\n");
        } else {
            sb.append("PRIVACY NOTICE: User has 'USER' role. Never expose platform aggregate revenues, user tables, or other users' private subscriptions.\n\n");
        }

        return sb.toString();
    }
}
