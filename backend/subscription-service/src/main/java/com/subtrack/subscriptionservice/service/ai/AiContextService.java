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

        // 1. Available Plans (Universal)
        List<Plan> activePlans = planRepository.findByActiveTrue();
        ctx.put("availablePlans", activePlans);

        // 2. User-specific Context (Strict RBAC isolation)
        if (userId != null) {
            List<SubscriptionResponse> userSubs = Collections.emptyList();
            try {
                userSubs = subscriptionService.getSubscriptionsByUserId(userId);
            } catch (Exception e) {
                logger.warn("Could not fetch user subscriptions for AI context: {}", e.getMessage());
            }
            ctx.put("userSubscriptions", userSubs);

            // Calculate active subscriptions and upcoming expiry
            List<SubscriptionResponse> activeSubs = userSubs.stream()
                    .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE)
                    .toList();
            ctx.put("activeSubscriptions", activeSubs);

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

            long totalSubs = allSubs.size();
            long activeCount = allSubs.stream().filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE).count();
            long expiredCount = allSubs.stream().filter(s -> s.getStatus() == SubscriptionStatus.EXPIRED).count();
            long cancelledCount = allSubs.stream().filter(s -> s.getStatus() == SubscriptionStatus.CANCELLED).count();

            ctx.put("systemTotalSubscriptions", totalSubs);
            ctx.put("systemActiveSubscriptions", activeCount);
            ctx.put("systemExpiredSubscriptions", expiredCount);
            ctx.put("systemCancelledSubscriptions", cancelledCount);

            // Fetch all users safely
            try {
                List<Map<String, Object>> users = userClient.getAllUsers();
                ctx.put("systemUsers", users != null ? users : Collections.emptyList());
                ctx.put("systemTotalUsers", users != null ? users.size() : 0);
            } catch (Exception e) {
                logger.warn("Could not fetch system users for Admin AI context: {}", e.getMessage());
                ctx.put("systemUsers", Collections.emptyList());
                ctx.put("systemTotalUsers", 0);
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
            } catch (Exception e) {
                logger.warn("Could not fetch system payments for Admin AI context: {}", e.getMessage());
                ctx.put("systemAllPayments", Collections.emptyList());
                ctx.put("systemTotalRevenue", BigDecimal.ZERO);
            }
        }

        return ctx;
    }

    public String buildPromptContext(Map<String, Object> ctx) {
        StringBuilder sb = new StringBuilder();
        String role = (String) ctx.get("role");
        Long userId = (Long) ctx.get("userId");
        String email = (String) ctx.get("email");

        sb.append("You are SubTrack AI, an intelligent, professional, and friendly Subscription & Recurring Revenue Assistant.\n");
        sb.append("Current User Role: ").append(role).append("\n");
        sb.append("User ID: ").append(userId).append(", Email: ").append(email).append("\n");
        sb.append("System Date: ").append(LocalDateTime.now()).append("\n\n");

        sb.append("--- AVAILABLE PUBLIC PLANS ---\n");
        @SuppressWarnings("unchecked")
        List<Plan> plans = (List<Plan>) ctx.get("availablePlans");
        if (plans != null && !plans.isEmpty()) {
            for (Plan p : plans) {
                sb.append(String.format("- Plan ID %d: %s | ₹%s for %d days | %s\n",
                        p.getId(), p.getName(), p.getPrice(), p.getDurationDays(), p.getDescription()));
            }
        } else {
            sb.append("No active plans configured.\n");
        }
        sb.append("\n");

        sb.append("--- USER'S SUBSCRIPTION DATA ---\n");
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> userSubs = (List<SubscriptionResponse>) ctx.get("userSubscriptions");
        if (userSubs != null && !userSubs.isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            for (SubscriptionResponse s : userSubs) {
                long daysLeft = ChronoUnit.DAYS.between(now, s.getExpiryDate());
                String planName = s.getPlan() != null ? s.getPlan().getName() : "Custom Plan";
                sb.append(String.format("- Subscription ID %d: Plan '%s' | Status: %s | Start: %s | Expiry: %s (%d days remaining)\n",
                        s.getId(), planName, s.getStatus(), s.getStartDate(), s.getExpiryDate(), daysLeft));
            }
        } else {
            sb.append("User has 0 subscriptions currently.\n");
        }
        sb.append("\n");

        sb.append("--- USER'S PAYMENT & INVOICE HISTORY ---\n");
        @SuppressWarnings("unchecked")
        List<PaymentResponse> payments = (List<PaymentResponse>) ctx.get("userPayments");
        BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");
        sb.append("Total Successful Spend: ₹").append(totalSpent != null ? totalSpent : BigDecimal.ZERO).append("\n");
        if (payments != null && !payments.isEmpty()) {
            for (PaymentResponse p : payments) {
                sb.append(String.format("- Invoice INV-%d | Txn Ref: %s | ₹%s | Status: %s | Date: %s\n",
                        p.getPaymentId(), p.getTransactionReference(), p.getAmount(), p.getStatus(), p.getPaymentDate()));
            }
        } else {
            sb.append("No payment transactions recorded for user.\n");
        }
        sb.append("\n");

        Long unreadNotifs = (Long) ctx.get("unreadNotificationsCount");
        sb.append("Unread Notifications: ").append(unreadNotifs != null ? unreadNotifs : 0).append("\n\n");

        if ("ADMIN".equalsIgnoreCase(role)) {
            sb.append("--- AUTHORIZED ADMIN SYSTEM METRICS ---\n");
            sb.append("Total Platform Subscriptions: ").append(ctx.get("systemTotalSubscriptions")).append("\n");
            sb.append("Active Subscriptions: ").append(ctx.get("systemActiveSubscriptions")).append("\n");
            sb.append("Expired Subscriptions: ").append(ctx.get("systemExpiredSubscriptions")).append("\n");
            sb.append("Cancelled Subscriptions: ").append(ctx.get("systemCancelledSubscriptions")).append("\n");
            sb.append("Total Registered Users: ").append(ctx.get("systemTotalUsers")).append("\n");
            sb.append("Total Revenue Collected: ₹").append(ctx.get("systemTotalRevenue")).append("\n\n");
        } else {
            sb.append("IMPORTANT PRIVACY RESTRICTION: This user has USER role. They are NOT authorized to view other users' records or global revenue statistics. If asked, politely inform them that system-wide analytics require Admin privileges.\n\n");
        }

        sb.append("Format your reply clearly using Markdown (bold text, clean bullet points, currency symbols ₹, and concise tables where helpful). Always provide helpful next steps.\n");

        return sb.toString();
    }
}
