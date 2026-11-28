package com.subtrack.subscriptionservice.service.ai;

import com.subtrack.subscriptionservice.dto.PaymentResponse;
import com.subtrack.subscriptionservice.dto.SubscriptionResponse;
import com.subtrack.subscriptionservice.entity.Plan;
import com.subtrack.subscriptionservice.enums.SubscriptionStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class RuleBasedAiService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");

    public String generateResponse(Long userId, String role, String userMessage, Map<String, Object> ctx) {
        String msg = (userMessage != null) ? userMessage.toLowerCase().trim() : "";
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);

        // 1. RBAC Security Check: Detect if regular USER is probing Admin-only statistics
        if (!isAdmin && containsAny(msg, "all users", "list users", "total users", "system revenue", "total revenue", "other users", "admin stats", "platform revenue")) {
            return "🔒 **Access Restricted**\n\n"
                    + "As a regular user, you only have authorization to view your personal subscriptions, invoices, and notification alerts.\n\n"
                    + "System-wide statistics and user demographics require **Administrator credentials** (`ADMIN` role).";
        }

        // 2. ADMIN INTENTS
        if (isAdmin) {
            // Admin: Users overview
            if (containsAny(msg, "user", "users", "registered", "customer", "customers", "members")) {
                return buildAdminUsersResponse(ctx);
            }

            // Admin: Financials / Revenue / Payments
            if (containsAny(msg, "revenue", "financial", "earnings", "income", "total payments", "sales", "collected")) {
                return buildAdminRevenueResponse(ctx);
            }

            // Admin: Subscription platform statistics
            if (containsAny(msg, "stat", "stats", "statistics", "overview", "metric", "metrics", "breakdown", "health")) {
                return buildAdminStatsResponse(ctx);
            }
        }

        // 3. COMMON / USER INTENTS

        // Intent: Expiry Date & Renewal Countdown
        if (containsAny(msg, "expire", "expiry", "expiring", "when does", "renewal date", "end date", "due date", "validity")) {
            return buildExpiryResponse(ctx);
        }

        // Intent: User's Subscriptions
        if (containsAny(msg, "my subscription", "my plan", "active subscription", "what do i have", "subscribed", "current plan", "my subscriptions")) {
            return buildUserSubscriptionsResponse(ctx);
        }

        // Intent: Payments & Invoices
        if (containsAny(msg, "invoice", "invoices", "payment", "payments", "receipt", "receipts", "bill", "billing", "transaction", "transactions")) {
            return buildUserPaymentsResponse(ctx);
        }

        // Intent: Available Plans / Pricing / Catalog
        if (containsAny(msg, "plan", "plans", "pricing", "catalog", "available", "cost", "price", "upgrade", "tier", "tiers", "packages")) {
            return buildPlansResponse(ctx);
        }

        // Intent: Notifications & Alerts
        if (containsAny(msg, "notification", "notifications", "alert", "alerts", "reminder", "reminders", "unread", "messages")) {
            return buildNotificationsResponse(ctx);
        }

        // Intent: Cancellation Instructions
        if (containsAny(msg, "cancel", "cancellation", "unsubscribe", "stop subscription")) {
            return "❌ **How to Cancel a Subscription**\n\n"
                    + "1. Go to **My Subscriptions** from the navigation bar.\n"
                    + "2. Locate the active subscription card you wish to terminate.\n"
                    + "3. Click the red **Cancel Subscription** button.\n"
                    + "4. Confirm the prompt.\n\n"
                    + "💡 *Note: Your plan will immediately be updated to `CANCELLED` status and auto-renewals will cease.*";
        }

        // Intent: Renewal Instructions
        if (containsAny(msg, "how to renew", "renew subscription", "renewal process", "recharge")) {
            return "🔄 **How to Renew a Subscription**\n\n"
                    + "1. Navigate to **My Subscriptions**.\n"
                    + "2. Find your subscription with `ACTIVE` or `EXPIRED` status.\n"
                    + "3. Click the blue **Renew** button.\n"
                    + "4. SubTrack's Mock Payment Gateway will automatically process payment (`TXN-...`) and extend your validity duration instantly!";
        }

        // Intent: Greetings & Introductions
        if (containsAny(msg, "hi", "hello", "hey", "greetings", "good morning", "good evening", "who are you", "help")) {
            return buildGreetingResponse(role, ctx);
        }

        // Fallback: Smart contextual summary
        return buildSmartOverviewResponse(role, ctx);
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private String buildExpiryResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
        if (activeSubs == null || activeSubs.isEmpty()) {
            return "ℹ️ **No Active Expiries Pending**\n\n"
                    + "You currently have no active subscriptions to renew. You can explore our available plans under the **Plans** page.";
        }

        LocalDateTime now = LocalDateTime.now();
        StringBuilder sb = new StringBuilder("⏳ **Your Upcoming Subscription Expiries**:\n\n");
        for (SubscriptionResponse sub : activeSubs) {
            long daysLeft = ChronoUnit.DAYS.between(now, sub.getExpiryDate());
            String urgencyEmoji = daysLeft <= 5 ? "🚨" : (daysLeft <= 15 ? "⚠️" : "✅");
            String planName = sub.getPlan() != null ? sub.getPlan().getName() : "Subscription #" + sub.getId();
            sb.append(String.format("- %s **%s**: Expiring on **%s** (%d days remaining)\n",
                    urgencyEmoji,
                    planName,
                    sub.getExpiryDate().format(DATE_FMT),
                    daysLeft));
        }

        SubscriptionResponse nearest = (SubscriptionResponse) ctx.get("nearestExpiry");
        if (nearest != null) {
            long daysLeft = ChronoUnit.DAYS.between(now, nearest.getExpiryDate());
            String nearestPlanName = nearest.getPlan() != null ? nearest.getPlan().getName() : "Subscription #" + nearest.getId();
            sb.append("\n💡 **Next Action**: Your nearest renewal is for **")
                    .append(nearestPlanName)
                    .append("** in ")
                    .append(daysLeft)
                    .append(" days. You can renew it at any time from the **My Subscriptions** page.");
        }

        return sb.toString();
    }

    private String buildUserSubscriptionsResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> subs = (List<SubscriptionResponse>) ctx.get("userSubscriptions");
        if (subs == null || subs.isEmpty()) {
            return "📋 **Your Subscriptions**\n\n"
                    + "You do not have any registered subscriptions yet.\n\n"
                    + "💡 *Tip: Head over to the **Plans** catalog to activate a Basic, Pro, or Enterprise subscription!*";
        }

        LocalDateTime now = LocalDateTime.now();
        StringBuilder sb = new StringBuilder("📋 **Your Subscriptions Overview** (" + subs.size() + " total):\n\n");
        for (SubscriptionResponse s : subs) {
            String badge = switch (s.getStatus()) {
                case ACTIVE -> "🟢 `ACTIVE`";
                case EXPIRED -> "🔴 `EXPIRED`";
                case CANCELLED -> "⚪ `CANCELLED`";
            };
            long daysLeft = ChronoUnit.DAYS.between(now, s.getExpiryDate());
            String planName = s.getPlan() != null ? s.getPlan().getName() : "Plan #" + s.getId();
            String price = s.getPlan() != null && s.getPlan().getPrice() != null ? s.getPlan().getPrice().toString() : "0.00";

            sb.append(String.format("### %s — %s\n", planName, badge));
            sb.append(String.format("- **Price**: ₹%s\n", price));
            sb.append(String.format("- **Duration**: %s to %s\n", s.getStartDate().format(DATE_FMT), s.getExpiryDate().format(DATE_FMT)));
            if (s.getStatus() == SubscriptionStatus.ACTIVE) {
                sb.append(String.format("- **Validity Left**: %d days\n", Math.max(0, daysLeft)));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private String buildUserPaymentsResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<PaymentResponse> payments = (List<PaymentResponse>) ctx.get("userPayments");
        BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");

        if (payments == null || payments.isEmpty()) {
            return "💳 **Billing & Payment Invoices**\n\n"
                    + "No payment records found for your account. Payments are generated automatically whenever you activate or renew a subscription.";
        }

        StringBuilder sb = new StringBuilder("💳 **Your Payment & Invoice History**\n\n");
        sb.append(String.format("💰 **Total Lifetime Spend**: **₹%s** across %d transactions.\n\n",
                totalSpent != null ? totalSpent : BigDecimal.ZERO, payments.size()));

        sb.append("| Invoice | Amount | Status | Transaction Ref | Date |\n");
        sb.append("| :--- | :--- | :---: | :--- | :--- |\n");

        for (PaymentResponse p : payments) {
            String dateStr = (p.getPaymentDate() != null) ? p.getPaymentDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) : "N/A";
            sb.append(String.format("| `INV-%d` | **₹%s** | %s | `%s` | %s |\n",
                    p.getPaymentId(), p.getAmount(), p.getStatus(), p.getTransactionReference(), dateStr));
        }

        sb.append("\n🧾 *You can click and view full printable invoice receipts from your Dashboard!*");
        return sb.toString();
    }

    private String buildPlansResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<Plan> plans = (List<Plan>) ctx.get("availablePlans");
        if (plans == null || plans.isEmpty()) {
            return "📦 Currently no active plans are published. Please check back shortly.";
        }

        StringBuilder sb = new StringBuilder("🌟 **Available SubTrack Plans & Pricing**:\n\n");
        for (Plan p : plans) {
            String tierIcon = p.getName().toLowerCase().contains("enterprise") ? "🥇" : (p.getName().toLowerCase().contains("pro") ? "🥈" : "🥉");
            sb.append(String.format("%s **%s** — **₹%s** (%d Days)\n", tierIcon, p.getName(), p.getPrice(), p.getDurationDays()));
            sb.append("  > ").append(p.getDescription()).append("\n\n");
        }
        sb.append("⚡ *Ready to subscribe? Visit the **Plans** page for instant one-click activation with mock payment!*");
        return sb.toString();
    }

    private String buildNotificationsResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> notifs = (List<Map<String, Object>>) ctx.get("userNotifications");
        Long unreadCount = (Long) ctx.get("unreadNotificationsCount");

        if (notifs == null || notifs.isEmpty()) {
            return "🔔 **Notifications & Alerts**\n\n"
                    + "You have no notification alerts at this time. All subscriptions are in good standing!";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("🔔 **Notification Center** (").append(unreadCount != null ? unreadCount : 0).append(" unread):\n\n");

        int count = 0;
        for (Map<String, Object> n : notifs) {
            if (count++ >= 5) break; // show top 5
            Object msg = n.get("message");
            Object type = n.get("type");
            Object isRead = n.get("read");
            String readMarker = Boolean.TRUE.equals(isRead) ? "✓" : "🔵 *New*";
            sb.append(String.format("- %s [%s] %s\n", readMarker, type, msg));
        }

        sb.append("\n📬 *Manage and mark all alerts as read from the top Notification Bell.*");
        return sb.toString();
    }

    private String buildAdminUsersResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> users = (List<Map<String, Object>>) ctx.get("systemUsers");
        int total = users != null ? users.size() : 0;

        long admins = 0;
        long regularUsers = 0;
        if (users != null) {
            admins = users.stream().filter(u -> "ADMIN".equalsIgnoreCase((String) u.get("role"))).count();
            regularUsers = total - admins;
        }

        StringBuilder sb = new StringBuilder("👥 **System User Demographics (Admin Insight)**:\n\n");
        sb.append(String.format("- **Total Registered Users**: **%d**\n", total));
        sb.append(String.format("- **Customer Accounts (`USER`)**: %d\n", regularUsers));
        sb.append(String.format("- **Administrator Accounts (`ADMIN`)**: %d\n\n", admins));

        if (users != null && !users.isEmpty()) {
            sb.append("Recent accounts:\n");
            for (int i = 0; i < Math.min(users.size(), 4); i++) {
                Map<String, Object> u = users.get(i);
                sb.append(String.format("- **%s** (%s) — Role: `%s`\n", u.get("name"), u.get("email"), u.get("role")));
            }
        }
        return sb.toString();
    }

    private String buildAdminRevenueResponse(Map<String, Object> ctx) {
        BigDecimal totalRevenue = (BigDecimal) ctx.get("systemTotalRevenue");
        @SuppressWarnings("unchecked")
        List<PaymentResponse> allPayments = (List<PaymentResponse>) ctx.get("systemAllPayments");
        int txnCount = allPayments != null ? allPayments.size() : 0;

        StringBuilder sb = new StringBuilder("💰 **Platform Revenue & Billing Analytics**:\n\n");
        sb.append(String.format("- **Gross Platform Revenue**: **₹%s**\n", totalRevenue != null ? totalRevenue : BigDecimal.ZERO));
        sb.append(String.format("- **Total Completed Transactions**: **%d**\n", txnCount));
        sb.append("- **Payment Gateway Mode**: `MOCK_SUCCESS` (100% processing reliability)\n\n");

        if (allPayments != null && !allPayments.isEmpty()) {
            sb.append("Latest transactions:\n");
            for (int i = 0; i < Math.min(allPayments.size(), 3); i++) {
                PaymentResponse p = allPayments.get(i);
                sb.append(String.format("- `INV-%d` (User #%d) | **₹%s** | `%s`\n",
                        p.getPaymentId(), p.getUserId(), p.getAmount(), p.getTransactionReference()));
            }
        }
        return sb.toString();
    }

    private String buildAdminStatsResponse(Map<String, Object> ctx) {
        Object total = ctx.get("systemTotalSubscriptions");
        Object active = ctx.get("systemActiveSubscriptions");
        Object expired = ctx.get("systemExpiredSubscriptions");
        Object cancelled = ctx.get("systemCancelledSubscriptions");
        BigDecimal revenue = (BigDecimal) ctx.get("systemTotalRevenue");
        Object totalUsers = ctx.get("systemTotalUsers");

        return "📊 **SubTrack System Health & Statistics**:\n\n"
                + String.format("- **Total Users**: %s\n", totalUsers != null ? totalUsers : 0)
                + String.format("- **Total Subscriptions Created**: %s\n", total != null ? total : 0)
                + String.format("  - 🟢 **Active**: %s\n", active != null ? active : 0)
                + String.format("  - 🔴 **Expired**: %s\n", expired != null ? expired : 0)
                + String.format("  - ⚪ **Cancelled**: %s\n", cancelled != null ? cancelled : 0)
                + String.format("- **Total Revenue Generated**: ₹%s\n\n", revenue != null ? revenue : BigDecimal.ZERO)
                + "⚡ *Scheduled tasks (`@Scheduled`) run automatically every 6 hours to detect expiries and dispatch alerts.*";
    }

    private String buildGreetingResponse(String role, Map<String, Object> ctx) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        if (isAdmin) {
            return "👋 **Hello Administrator!**\n\n"
                    + "I am your SubTrack AI Assistant. I can help you monitor:\n"
                    + "- 👥 Registered users and account statistics\n"
                    + "- 💰 Platform recurring revenue and payment reports\n"
                    + "- 📊 Subscription retention and health breakdown\n"
                    + "- 📦 Catalog plans and system alerts\n\n"
                    + "*What would you like to inspect today?*";
        } else {
            @SuppressWarnings("unchecked")
            List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
            int activeCount = (activeSubs != null) ? activeSubs.size() : 0;
            return "👋 **Hello! Welcome to SubTrack AI Assistant.**\n\n"
                    + String.format("You currently have **%d active subscription(s)**.\n\n", activeCount)
                    + "You can ask me questions like:\n"
                    + "- *\"What are my active subscriptions?\"*\n"
                    + "- *\"When is my next renewal date?\"*\n"
                    + "- *\"Show my recent payment invoices\"*\n"
                    + "- *\"What subscription plans are available?\"*\n"
                    + "- *\"How do I cancel or renew my plan?\"*";
        }
    }

    private String buildSmartOverviewResponse(String role, Map<String, Object> ctx) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        if (isAdmin) {
            return "🤖 **SubTrack AI Admin Assistant**\n\n"
                    + "I analyzed your question against real-time system databases. Here is your current platform snapshot:\n\n"
                    + "- **Total Users**: " + ctx.get("systemTotalUsers") + "\n"
                    + "- **Active Subscriptions**: " + ctx.get("systemActiveSubscriptions") + "\n"
                    + "- **Total Revenue Collected**: ₹" + ctx.get("systemTotalRevenue") + "\n\n"
                    + "You can ask me specific questions about users, payment reports, or plan management!";
        } else {
            @SuppressWarnings("unchecked")
            List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
            int activeCount = (activeSubs != null) ? activeSubs.size() : 0;
            BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");

            return "🤖 **SubTrack AI Assistant Overview**\n\n"
                    + String.format("I checked your real-time records:\n\n"
                            + "- **Active Subscriptions**: **%d**\n"
                            + "- **Total Lifetime Spend**: **₹%s**\n"
                            + "- **Unread Alerts**: **%s**\n\n"
                            + "Ask me about your **renewal dates**, **invoices**, or **available plans**!",
                    activeCount,
                    totalSpent != null ? totalSpent : BigDecimal.ZERO,
                    ctx.get("unreadNotificationsCount"));
        }
    }
}
