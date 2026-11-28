package com.subtrack.subscriptionservice.service.ai;

import com.subtrack.subscriptionservice.dto.ChatMessageDto;
import com.subtrack.subscriptionservice.dto.PaymentResponse;
import com.subtrack.subscriptionservice.dto.PlanDto;
import com.subtrack.subscriptionservice.dto.SubscriptionResponse;
import com.subtrack.subscriptionservice.entity.Plan;
import com.subtrack.subscriptionservice.enums.SubscriptionStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class RuleBasedAiService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final DateTimeFormatter FULL_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public String generateResponse(Long userId, String role, String userMessage, Map<String, Object> ctx) {
        return generateResponse(userId, role, userMessage, ctx, Collections.emptyList());
    }

    public String generateResponse(Long userId, String role, String userMessage, Map<String, Object> ctx, List<ChatMessageDto> history) {
        String rawMsg = (userMessage != null) ? userMessage.trim() : "";
        String msg = rawMsg.toLowerCase();
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        String userName = (String) ctx.getOrDefault("userName", "there");

        // 1. RBAC Security Check: Prevent regular USER from viewing system-wide Admin analytics
        if (!isAdmin && containsAny(msg, "all users", "list users", "total users", "system revenue", "total revenue", "other users", "admin stats", "platform revenue", "all subscriptions", "churn")) {
            return "🔒 **Access Restricted — Administrative Authorization Required**\n\n"
                    + "As a customer account (`USER`), your session is securely restricted to your own personal subscriptions, payment invoices, and alerts.\n\n"
                    + "System-wide metrics, platform revenue reports, and user demographics require **Administrator credentials** (`ADMIN` role).";
        }

        // 2. CHECK IF QUERY TOUCHES SUBTRACK-SPECIFIC DOMAINS
        boolean hasSubTrackQuery = containsAny(msg,
                "subscription", "subscriptions", "plan", "plans", "pricing", "catalog",
                "expire", "expiry", "expiring", "validity", "renewal", "renew",
                "cancel", "cancellation", "invoice", "invoices", "payment", "payments",
                "receipt", "receipts", "spend", "spent", "cost", "price",
                "notification", "notifications", "alert", "alerts",
                "user", "users", "revenue", "stat", "stats", "statistics", "health",
                "refund", "refunds", "coupon", "coupons", "compare", "best value");

        // 3. PURE CASUAL & PERSONAL CONVERSATIONS (When no specific SubTrack action is requested)
        if (!hasSubTrackQuery) {
            // "How are you?" / Well-being
            if (isHowAreYou(msg)) {
                return buildHowAreYouResponse(userName, ctx);
            }

            // User sharing their positive state ("I'm good", "Doing fine")
            if (isUserStatus(msg)) {
                return buildUserStatusResponse(userName, ctx);
            }

            // Gratitude / Thanks
            if (isGratitude(msg)) {
                return buildGratitudeResponse(userName);
            }

            // Farewells / Goodbyes
            if (isFarewell(msg)) {
                return buildFarewellResponse(userName);
            }

            // Identity / Bot Persona ("Who are you?", "Who created you?")
            if (isIdentity(msg)) {
                return buildIdentityResponse(userName);
            }

            // Humor / Jokes
            if (containsAny(msg, "joke", "tell me a joke", "make me laugh", "funny")) {
                return buildJokeResponse();
            }

            // Greetings ("Hi", "Hello", "Good morning", "Good evening", "Hey")
            if (isGreeting(msg)) {
                return buildGreetingResponse(role, ctx, msg, userName);
            }
        }

        // 4. CONVERSATIONAL CONTEXT & FOLLOW-UP RESOLUTION
        // Check if user is referencing an entity from previous turns ("it", "that", "this plan", "my renewal", "how to renew it", "when does it expire")
        if (history != null && !history.isEmpty() && isFollowUpQuery(msg)) {
            String resolvedResponse = handleContextualFollowUp(msg, ctx, history);
            if (resolvedResponse != null) {
                return resolvedResponse;
            }
        }

        // 5. HYBRID CONVERSATIONAL PREFIX
        // When user combines small talk with a query (e.g. "Good morning! Show my invoices")
        String greetingPrefix = getConversationalPrefix(msg, userName);

        // 6. ADMIN INTENTS
        if (isAdmin) {
            // Admin: Users & Demographics
            if (containsAny(msg, "user", "users", "registered", "customer", "customers", "members", "demographic", "demographics")) {
                return attachPrefix(greetingPrefix, buildAdminUsersResponse(ctx));
            }

            // Admin: Revenue, Payments & Financials
            if (containsAny(msg, "revenue", "financial", "earnings", "income", "total payments", "sales", "collected", "arpu", "aov", "cash flow")) {
                return attachPrefix(greetingPrefix, buildAdminRevenueResponse(ctx));
            }

            // Admin: Subscription health & System statistics
            if (containsAny(msg, "stat", "stats", "statistics", "overview", "metric", "metrics", "breakdown", "health", "retention", "summary", "report", "executive")) {
                return attachPrefix(greetingPrefix, buildAdminStatsResponse(ctx));
            }
        }

        // 7. SPECIFIC PLAN INQUIRIES & COMPARISONS
        @SuppressWarnings("unchecked")
        List<Plan> availablePlans = (List<Plan>) ctx.get("availablePlans");

        // Specific Plan Match (e.g. "Basic Monthly", "Pro Quarterly", "Enterprise Annual")
        Plan matchedPlan = findMatchingPlan(msg, availablePlans);
        if (matchedPlan != null && !containsAny(msg, "compare", "which plan", "best value", "all plans")) {
            return attachPrefix(greetingPrefix, buildSpecificPlanDetail(matchedPlan, availablePlans));
        }

        // Plan Comparison & Best Value recommendation
        if (containsAny(msg, "best value", "which plan", "compare", "comparison", "recommend", "recommendation", "which one should i", "choose")) {
            return attachPrefix(greetingPrefix, buildPlanComparisonResponse(availablePlans));
        }

        // All Available Plans / Pricing Catalog
        if (containsAny(msg, "plan", "plans", "pricing", "catalog", "available", "cost", "price", "upgrade", "tier", "tiers", "packages")) {
            return attachPrefix(greetingPrefix, buildPlansResponse(ctx));
        }

        // 8. USER SUBSCRIPTIONS & EXPIRIES

        // Expiry Date & Renewal Countdown
        if (containsAny(msg, "expire", "expiry", "expiring", "when does", "renewal date", "end date", "due date", "validity", "how many days left", "days remaining")) {
            return attachPrefix(greetingPrefix, buildExpiryResponse(ctx));
        }

        // Renewal Instructions
        if (containsAny(msg, "how to renew", "renew subscription", "renewal process", "recharge", "extend", "how do i renew")) {
            return attachPrefix(greetingPrefix, buildRenewalGuide(ctx));
        }

        // Cancellation Instructions
        if (containsAny(msg, "cancel", "cancellation", "unsubscribe", "stop subscription", "how to cancel")) {
            return attachPrefix(greetingPrefix, buildCancellationGuide(ctx));
        }

        // Refunds & Discounts (Clear factual negative handling)
        if (containsAny(msg, "refund", "refunds", "money back", "discount", "discounts", "coupon", "coupons", "promo code", "voucher")) {
            return "💡 **Payment & Discount Policies**\n\n"
                    + "- **Coupons & Promo Codes**: SubTrack plans are already priced with multi-tier bulk duration discounts (e.g. Enterprise Annual saves ~38% compared to monthly).\n"
                    + "- **Refund Policy**: SubTrack currently operates with our instant mock payment gateway for testing and demonstration. Paid transactions are non-refundable in this sandbox mode.\n\n"
                    + "*If you wish to switch or cancel a plan, you can do so at any time directly from the **My Subscriptions** page.*";
        }

        // User's Subscriptions Overview
        if (containsAny(msg, "my subscription", "my plan", "active subscription", "what do i have", "subscribed", "current plan", "my subscriptions", "status")) {
            return attachPrefix(greetingPrefix, buildUserSubscriptionsResponse(ctx));
        }

        // Total Lifetime Spend Inquiry
        if (containsAny(msg, "how much have i spent", "total spend", "total spent", "total money", "lifetime spend", "how much did i pay")) {
            return attachPrefix(greetingPrefix, buildUserTotalSpendResponse(ctx));
        }

        // Payments, Invoices & Receipts
        if (containsAny(msg, "invoice", "invoices", "payment", "payments", "receipt", "receipts", "bill", "billing", "transaction", "transactions")) {
            return attachPrefix(greetingPrefix, buildUserPaymentsResponse(ctx));
        }

        // Notifications & Alerts
        if (containsAny(msg, "notification", "notifications", "alert", "alerts", "reminder", "reminders", "unread", "messages")) {
            return attachPrefix(greetingPrefix, buildNotificationsResponse(ctx));
        }

        // Greetings & Introductions Fallback
        if (isGreeting(msg)) {
            return buildGreetingResponse(role, ctx, msg, userName);
        }

        // Fallback: Smart contextual summary
        return buildSmartOverviewResponse(role, ctx);
    }

    // =========================================================================
    // NATURAL CONVERSATION HELPERS
    // =========================================================================

    private boolean isGreeting(String msg) {
        return containsAny(msg, "hi", "hello", "hey", "greetings", "good morning", "good afternoon", "good evening", "good day", "what's up", "whats up", "sup", "namaste");
    }

    private boolean isHowAreYou(String msg) {
        return containsAny(msg, "how are you", "how are u", "how r u", "how're you", "how are you doing", "how do you do", "how is it going", "how's it going", "how have you been", "how are things", "hope you are well", "hope you're doing well", "how are you today");
    }

    private boolean isUserStatus(String msg) {
        return containsAny(msg, "i am fine", "i'm fine", "i am good", "i'm good", "doing well", "doing great", "all good", "i am doing well", "i'm doing well", "pretty good", "not bad", "fine thank you", "fine thanks", "good thanks");
    }

    private boolean isGratitude(String msg) {
        return containsAny(msg, "thank you", "thanks", "thank u", "thx", "appreciate it", "much appreciated", "grateful", "you're awesome", "you are awesome", "great job", "nice work", "superb", "helpful", "perfect thanks", "thanks a lot");
    }

    private boolean isFarewell(String msg) {
        return containsAny(msg, "bye", "goodbye", "good bye", "see you", "see ya", "take care", "have a good day", "have a nice day", "have a great day", "good night", "catch you later", "talk to you later");
    }

    private boolean isIdentity(String msg) {
        return containsAny(msg, "who made you", "who created you", "who built you", "who developed you", "who are you", "what is your name", "what are you", "what can you do", "your capabilities", "are you human", "are you a robot", "are you ai", "are you real");
    }

    private String getConversationalPrefix(String msg, String userName) {
        String greeting = "";
        if (msg.contains("good morning")) {
            greeting = "Good morning, " + userName + "! 👋";
        } else if (msg.contains("good afternoon")) {
            greeting = "Good afternoon, " + userName + "! 👋";
        } else if (msg.contains("good evening")) {
            greeting = "Good evening, " + userName + "! 👋";
        } else if (containsAny(msg, "hi", "hello", "hey")) {
            greeting = "Hello, " + userName + "! 👋";
        } else if (containsAny(msg, "thank you", "thanks", "thx")) {
            greeting = "You're very welcome, " + userName + "! 😊";
        }
        return greeting;
    }

    private String attachPrefix(String prefix, String body) {
        if (prefix == null || prefix.isBlank()) {
            return body;
        }
        return prefix + "\n\n" + body;
    }

    private String buildHowAreYouResponse(String userName, Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
        int count = activeSubs != null ? activeSubs.size() : 0;

        return String.format("I'm doing wonderful, thank you for asking, **%s**! 😊\n\n"
                + "All SubTrack microservices and database systems are operating with **100%% uptime**.\n\n"
                + "You currently have **%d active subscription(s)** in your account. How can I help you today? Feel free to ask about your renewal dates, billing invoices, or available catalog plans!",
                userName, count);
    }

    private String buildUserStatusResponse(String userName, Map<String, Object> ctx) {
        return String.format("That's fantastic to hear, **%s**! 😊 I'm glad you're having a good day.\n\n"
                + "Whenever you're ready, I'm here to assist you with:\n"
                + "- 📋 Checking active subscriptions and validity countdowns\n"
                + "- 💳 Viewing your payment invoices and receipts\n"
                + "- 🌟 Comparing available subscription plans for best savings\n\n"
                + "*What would you like to review today?*", userName);
    }

    private String buildGratitudeResponse(String userName) {
        return String.format("You're very welcome, **%s**! 😊 It is truly my pleasure to assist you.\n\n"
                + "If you ever have more questions about your subscriptions, renewal dates, or invoices, feel free to ask anytime. Have a wonderful day!",
                userName);
    }

    private String buildFarewellResponse(String userName) {
        return String.format("Goodbye, **%s**! 👋 Have a wonderful day ahead!\n\n"
                + "I'll be right here whenever you need to check your renewals or manage your SubTrack subscriptions. Take care and see you soon! ✨",
                userName);
    }

    private String buildIdentityResponse(String userName) {
        return String.format("I am **SubTrack AI**, your dedicated Subscription & Recurring Revenue Assistant! 🚀\n\n"
                + "I was developed by the **SubTrack Engineering Team** to provide real-time, microservice-connected assistance.\n\n"
                + "#### 🔍 What I can do for you, %s:\n"
                + "- **Subscriptions**: Monitor active plans, validity countdowns, and renewal schedules\n"
                + "- **Billing**: Retrieve digital invoices, transaction references, and lifetime spend\n"
                + "- **Catalog**: Compare plans with daily cost calculations and value recommendations\n"
                + "- **Admin Copilot**: Provide platform user demographics, revenue reports, and retention statistics\n\n"
                + "Feel free to chat with me or ask any question!", userName);
    }

    private String buildJokeResponse() {
        return "Why do Java developers wear glasses? Because they don't C#! 😄☕\n\n"
                + "Speaking of smooth code, all your SubTrack microservices are up and running cleanly!";
    }

    private String buildGreetingResponse(String role, Map<String, Object> ctx, String msg, String userName) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        int hour = LocalDateTime.now().getHour();
        String timeGreeting = hour < 12 ? "Good morning" : (hour < 17 ? "Good afternoon" : "Good evening");

        if (isAdmin) {
            return String.format("👋 **%s, %s!** Welcome to your SubTrack Admin Assistant.\n\n"
                    + "I have real-time synchronization with all system databases. You can ask me about:\n"
                    + "- 👥 **Registered Users**: Customer accounts and admin statistics\n"
                    + "- 💰 **Revenue Reports**: Gross platform revenue, ARPU, and transactions\n"
                    + "- 📊 **Subscription Analytics**: Active retention, expiries, and system health\n"
                    + "- 📦 **Catalog Plans**: Available pricing tiers and features\n\n"
                    + "*How can I assist you with platform management today?*", timeGreeting, userName);
        } else {
            @SuppressWarnings("unchecked")
            List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
            int activeCount = (activeSubs != null) ? activeSubs.size() : 0;

            return String.format("👋 **%s, %s!** Welcome to SubTrack AI.\n\n"
                    + "I'm your personal subscription concierge. You currently have **%d active subscription(s)**.\n\n"
                    + "Feel free to ask me:\n"
                    + "- *\"What are my active subscriptions?\"*\n"
                    + "- *\"When is my next renewal date?\"*\n"
                    + "- *\"Which plan offers the best value?\"*\n"
                    + "- *\"Show my payment invoices\"*\n"
                    + "- *\"How do I renew or cancel my subscription?\"*\n\n"
                    + "*How can I help you today?*", timeGreeting, userName, activeCount);
        }
    }

    // =========================================================================
    // SUBTRACK DOMAIN HELPERS
    // =========================================================================

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private boolean isFollowUpQuery(String msg) {
        return containsAny(msg, "it", "that", "this", "my plan", "the plan", "the subscription", "renew it", "cancel it", "when does it", "how much is it", "expire", "cost", "features");
    }

    private String handleContextualFollowUp(String msg, Map<String, Object> ctx, List<ChatMessageDto> history) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
        @SuppressWarnings("unchecked")
        List<Plan> availablePlans = (List<Plan>) ctx.get("availablePlans");

        // Follow-up about expiry
        if (containsAny(msg, "expire", "expiry", "when", "days left", "remaining", "validity")) {
            return buildExpiryResponse(ctx);
        }

        // Follow-up about renewal
        if (containsAny(msg, "renew", "extend", "continue", "recharge")) {
            return buildRenewalGuide(ctx);
        }

        // Follow-up about cancellation
        if (containsAny(msg, "cancel", "stop", "end", "terminate")) {
            return buildCancellationGuide(ctx);
        }

        // Follow-up about cost or features of a previously discussed plan
        if (containsAny(msg, "cost", "price", "how much", "feature", "features", "details")) {
            for (int i = history.size() - 1; i >= Math.max(0, history.size() - 4); i--) {
                String prevText = history.get(i).getText().toLowerCase();
                Plan p = findMatchingPlan(prevText, availablePlans);
                if (p != null) {
                    return buildSpecificPlanDetail(p, availablePlans);
                }
            }
            if (activeSubs != null && !activeSubs.isEmpty()) {
                SubscriptionResponse latest = activeSubs.get(0);
                String planName = latest.getPlan() != null ? latest.getPlan().getName() : "Your plan";
                BigDecimal price = latest.getPlan() != null ? latest.getPlan().getPrice() : BigDecimal.ZERO;
                return String.format("### 💳 Subscription Pricing Details\n\nYour active **%s** costs **₹%s** per billing cycle.\n\nVisit **My Subscriptions** to manage billing or explore the **Plans** page to upgrade.", planName, price);
            }
        }

        return null;
    }

    private Plan findMatchingPlan(String text, List<Plan> plans) {
        if (plans == null || text == null) return null;
        for (Plan p : plans) {
            String planName = p.getName().toLowerCase();
            if (text.contains(planName)) {
                return p;
            }
            // Partial match for distinct tiers
            if (text.contains("pro") && planName.contains("pro")) return p;
            if (text.contains("enterprise") && planName.contains("enterprise")) return p;
            if (text.contains("basic") && planName.contains("basic")) return p;
        }
        return null;
    }

    private String buildSpecificPlanDetail(Plan plan, List<Plan> allPlans) {
        BigDecimal dailyCost = (plan.getDurationDays() > 0 && plan.getPrice() != null)
                ? plan.getPrice().divide(BigDecimal.valueOf(plan.getDurationDays()), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("### 🌟 Plan Deep Dive: %s\n\n", plan.getName()));
        sb.append(String.format("- **Price**: **₹%s**\n", plan.getPrice()));
        sb.append(String.format("- **Validity Duration**: **%d days** (~%d months)\n", plan.getDurationDays(), Math.round(plan.getDurationDays() / 30.0)));
        sb.append(String.format("- **Effective Daily Cost**: **₹%s / day**\n", dailyCost));
        sb.append(String.format("- **Status**: %s\n\n", plan.isActive() ? "🟢 Available for Instant Activation" : "🔴 Inactive"));

        sb.append("#### 📋 Plan Overview & Features:\n");
        sb.append("> ").append(plan.getDescription()).append("\n\n");
        sb.append("- Automated real-time email & in-app expiry notifications\n");
        sb.append("- Instant mock payment processing with verifiable transaction reference\n");
        sb.append("- Downloadable digital invoices and renewal management\n\n");

        sb.append("💡 **How to Subscribe**:\n");
        sb.append("Visit the **Plans** page in the navigation bar and click **Subscribe** to activate this plan immediately!");
        return sb.toString();
    }

    private String buildPlanComparisonResponse(List<Plan> plans) {
        if (plans == null || plans.isEmpty()) {
            return "📦 **Plan Catalog**\n\nCurrently no active plans are configured in the system.";
        }

        StringBuilder sb = new StringBuilder("### 📊 SubTrack Plan Comparison & Value Recommendation\n\n");
        sb.append("| Plan Name | Price | Duration | Cost / Day | Value Rating | Best Suited For |\n");
        sb.append("| :--- | :--- | :--- | :--- | :---: | :--- |\n");

        Plan bestValuePlan = null;
        BigDecimal lowestDailyRate = BigDecimal.valueOf(Double.MAX_VALUE);

        for (Plan p : plans) {
            BigDecimal dailyCost = (p.getDurationDays() > 0 && p.getPrice() != null)
                    ? p.getPrice().divide(BigDecimal.valueOf(p.getDurationDays()), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            if (p.getDurationDays() > 0 && dailyCost.compareTo(lowestDailyRate) < 0) {
                lowestDailyRate = dailyCost;
                bestValuePlan = p;
            }

            String stars = p.getDurationDays() >= 300 ? "⭐⭐⭐⭐⭐" : (p.getDurationDays() >= 80 ? "⭐⭐⭐⭐" : "⭐⭐⭐");
            String audience = p.getDurationDays() >= 300 ? "Best Value! Power teams & yearly tracking"
                    : (p.getDurationDays() >= 80 ? "Freelancers & small projects (Savings)" : "Trial & short-term usage");

            sb.append(String.format("| **%s** | ₹%s | %d Days | ₹%s/day | %s | %s |\n",
                    p.getName(), p.getPrice(), p.getDurationDays(), dailyCost, stars, audience));
        }

        if (bestValuePlan != null) {
            sb.append("\n💡 **AI Recommendation**:\n");
            sb.append(String.format("If you are looking for maximum savings, **%s** offers the most economical rate at just **₹%s per day**!\n\n",
                    bestValuePlan.getName(), lowestDailyRate));
        }
        sb.append("⚡ *Ready to subscribe? Navigate to the **Plans** page to activate with one-click mock payment!*");
        return sb.toString();
    }

    private String buildExpiryResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
        if (activeSubs == null || activeSubs.isEmpty()) {
            return "⏳ **Subscription Expiry Status**\n\n"
                    + "You currently have **no active subscriptions running**. There are no pending renewal deadlines.\n\n"
                    + "👉 Visit the **Plans** page to choose and activate a subscription.";
        }

        LocalDateTime now = LocalDateTime.now();
        StringBuilder sb = new StringBuilder("⏳ **Your Active Subscription Expiry Dates**:\n\n");
        for (SubscriptionResponse sub : activeSubs) {
            long daysLeft = ChronoUnit.DAYS.between(now, sub.getExpiryDate());
            String urgency;
            if (daysLeft <= 5) {
                urgency = "🚨 **URGENT** (" + daysLeft + " days remaining)";
            } else if (daysLeft <= 15) {
                urgency = "⚠️ **EXPIRING SOON** (" + daysLeft + " days remaining)";
            } else {
                urgency = "🟢 **ACTIVE & HEALTHY** (" + daysLeft + " days remaining)";
            }

            String planName = sub.getPlan() != null ? sub.getPlan().getName() : "Subscription #" + sub.getId();
            BigDecimal price = sub.getPlan() != null ? sub.getPlan().getPrice() : BigDecimal.ZERO;

            sb.append(String.format("### %s\n", planName));
            sb.append(String.format("- **Expiry Date**: **%s**\n", sub.getExpiryDate().format(DATE_FMT)));
            sb.append(String.format("- **Renewal Price**: ₹%s\n", price));
            sb.append(String.format("- **Status**: %s\n\n", urgency));
        }

        SubscriptionResponse nearest = (SubscriptionResponse) ctx.get("nearestExpiry");
        if (nearest != null) {
            long daysLeft = ChronoUnit.DAYS.between(now, nearest.getExpiryDate());
            String planName = nearest.getPlan() != null ? nearest.getPlan().getName() : "Plan #" + nearest.getId();
            sb.append(String.format("📌 **Next Action**: Your nearest renewal is for **%s** in **%d days**.\n", planName, daysLeft));
            sb.append("You can renew ahead of time under **My Subscriptions** without losing any remaining days!");
        }

        return sb.toString();
    }

    private String buildRenewalGuide(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
        StringBuilder sb = new StringBuilder("🔄 **How to Renew Your Subscription**\n\n");

        if (activeSubs != null && !activeSubs.isEmpty()) {
            SubscriptionResponse sub = activeSubs.get(0);
            String planName = sub.getPlan() != null ? sub.getPlan().getName() : "Active Plan";
            BigDecimal price = sub.getPlan() != null ? sub.getPlan().getPrice() : BigDecimal.ZERO;
            sb.append(String.format("You are currently subscribed to **%s** (Renewal Cost: **₹%s**).\n\n", planName, price));
        }

        sb.append("**Step-by-Step Instructions**:\n");
        sb.append("1. Click on **My Subscriptions** in the navigation bar.\n");
        sb.append("2. Locate your active or expired subscription card.\n");
        sb.append("3. Click the blue **Renew** button.\n");
        sb.append("4. SubTrack's automated Payment Service will process the transaction (`TXN-...`) and immediately extend your validity period.\n\n");
        sb.append("💡 *Note: Renewing before the expiry date seamlessly adds the new duration onto your current end date.*");
        return sb.toString();
    }

    private String buildCancellationGuide(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
        StringBuilder sb = new StringBuilder("❌ **How to Cancel a Subscription**\n\n");

        if (activeSubs != null && !activeSubs.isEmpty()) {
            SubscriptionResponse sub = activeSubs.get(0);
            String planName = sub.getPlan() != null ? sub.getPlan().getName() : "Subscription";
            sb.append(String.format("You have an active subscription for **%s**.\n\n", planName));
        }

        sb.append("**Steps to Cancel**:\n");
        sb.append("1. Go to **My Subscriptions**.\n");
        sb.append("2. Find the subscription you wish to stop.\n");
        sb.append("3. Click the red **Cancel Subscription** button.\n");
        sb.append("4. Confirm the cancellation prompt.\n\n");
        sb.append("⚠️ *Once cancelled, the subscription status will update to `CANCELLED` and scheduled automated renewal alerts will immediately stop.*");
        return sb.toString();
    }

    private String buildUserSubscriptionsResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<SubscriptionResponse> subs = (List<SubscriptionResponse>) ctx.get("userSubscriptions");
        if (subs == null || subs.isEmpty()) {
            return "📋 **Your Subscriptions**\n\n"
                    + "You do not have any registered subscriptions yet.\n\n"
                    + "👉 Visit the **Plans** catalog to activate a Basic, Pro, or Enterprise subscription!";
        }

        LocalDateTime now = LocalDateTime.now();
        StringBuilder sb = new StringBuilder(String.format("📋 **Your Subscriptions Overview** (%d total):\n\n", subs.size()));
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
            sb.append(String.format("- **Billing Window**: %s to %s\n", s.getStartDate().format(DATE_FMT), s.getExpiryDate().format(DATE_FMT)));
            if (s.getStatus() == SubscriptionStatus.ACTIVE) {
                String urgency = daysLeft <= 5 ? "🚨 Urgent" : (daysLeft <= 15 ? "⚠️ Expiring soon" : "🟢 In good standing");
                sb.append(String.format("- **Validity Left**: **%d days** (%s)\n", Math.max(0, daysLeft), urgency));
            } else if (s.getStatus() == SubscriptionStatus.EXPIRED) {
                sb.append(String.format("- **Expired**: %d days ago (Ready for renewal)\n", Math.abs(daysLeft)));
            }
            sb.append("\n");
        }
        sb.append("💡 *Manage your subscriptions, renewal, and cancellation directly under **My Subscriptions**.*");
        return sb.toString();
    }

    private String buildUserTotalSpendResponse(Map<String, Object> ctx) {
        BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");
        @SuppressWarnings("unchecked")
        List<PaymentResponse> payments = (List<PaymentResponse>) ctx.get("userPayments");
        int count = payments != null ? payments.size() : 0;

        StringBuilder sb = new StringBuilder("💰 **Your Total Spending Summary**\n\n");
        sb.append(String.format("- **Total Lifetime Spend**: **₹%s**\n", totalSpent != null ? totalSpent : BigDecimal.ZERO));
        sb.append(String.format("- **Successful Transactions**: **%d**\n", count));

        if (count > 0) {
            BigDecimal avgSpend = totalSpent != null ? totalSpent.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            sb.append(String.format("- **Average Transaction Value**: ₹%s\n\n", avgSpend));
            sb.append("Would you like to see your recent payment invoices? Ask *\"Show my invoices\"*!");
        } else {
            sb.append("\nNo completed payments recorded yet. Subscriptions can be activated from the **Plans** page.");
        }
        return sb.toString();
    }

    private String buildUserPaymentsResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<PaymentResponse> payments = (List<PaymentResponse>) ctx.get("userPayments");
        BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");

        if (payments == null || payments.isEmpty()) {
            return "💳 **Billing & Payment Invoices**\n\n"
                    + "No payment records found for your account.\n\n"
                    + "Payment receipts and digital invoices are generated automatically whenever you activate or renew a subscription.";
        }

        StringBuilder sb = new StringBuilder("💳 **Your Payment & Invoice History**\n\n");
        sb.append(String.format("💰 **Total Lifetime Spend**: **₹%s** across **%d** completed transactions.\n\n",
                totalSpent != null ? totalSpent : BigDecimal.ZERO, payments.size()));

        sb.append("| Invoice ID | Amount | Status | Transaction Reference | Date |\n");
        sb.append("| :--- | :--- | :---: | :--- | :--- |\n");

        for (PaymentResponse p : payments) {
            String dateStr = (p.getPaymentDate() != null) ? p.getPaymentDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) : "N/A";
            sb.append(String.format("| `INV-%d` | **₹%s** | `%s` | `%s` | %s |\n",
                    p.getPaymentId(), p.getAmount(), p.getStatus(), p.getTransactionReference(), dateStr));
        }

        sb.append("\n🧾 *All transactions are verified through the SubTrack Payment Gateway.*");
        return sb.toString();
    }

    private String buildPlansResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<Plan> plans = (List<Plan>) ctx.get("availablePlans");
        if (plans == null || plans.isEmpty()) {
            return "📦 Currently no active plans are published in the catalog. Please check back shortly.";
        }

        StringBuilder sb = new StringBuilder("🌟 **Available SubTrack Subscription Plans**:\n\n");
        for (Plan p : plans) {
            BigDecimal dailyCost = (p.getDurationDays() > 0 && p.getPrice() != null)
                    ? p.getPrice().divide(BigDecimal.valueOf(p.getDurationDays()), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            String tierIcon = p.getName().toLowerCase().contains("enterprise") ? "🥇" : (p.getName().toLowerCase().contains("pro") ? "🥈" : "🥉");
            sb.append(String.format("### %s %s — **₹%s** (%d Days)\n", tierIcon, p.getName(), p.getPrice(), p.getDurationDays()));
            sb.append(String.format("- **Daily Cost**: ~₹%s / day\n", dailyCost));
            sb.append("- **Features**: ").append(p.getDescription()).append("\n\n");
        }
        sb.append("⚡ *Ready to subscribe? Visit the **Plans** page for instant one-click activation!*");
        return sb.toString();
    }

    private String buildNotificationsResponse(Map<String, Object> ctx) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> notifs = (List<Map<String, Object>>) ctx.get("userNotifications");
        Long unreadCount = (Long) ctx.get("unreadNotificationsCount");

        if (notifs == null || notifs.isEmpty()) {
            return "🔔 **Notification Center**\n\n"
                    + "You have **0 unread alerts** at this time. All your subscriptions are currently in good standing!";
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("🔔 **Notification Center** (%d unread alerts):\n\n", unreadCount != null ? unreadCount : 0));

        int count = 0;
        for (Map<String, Object> n : notifs) {
            if (count++ >= 5) break;
            Object msg = n.get("message");
            Object type = n.get("type");
            Object isRead = n.get("read");
            String readMarker = Boolean.TRUE.equals(isRead) ? "✓ *Read*" : "🔵 **NEW**";
            sb.append(String.format("- %s `[%s]` %s\n", readMarker, type != null ? type : "ALERT", msg));
        }

        sb.append("\n📬 *Manage alerts and mark as read via the Notification Bell in your dashboard.*");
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

        StringBuilder sb = new StringBuilder("👥 **SubTrack User Accounts & Demographics (Admin View)**:\n\n");
        sb.append(String.format("- **Total Registered Users**: **%d**\n", total));
        sb.append(String.format("- **Customer Accounts (`USER`)**: **%d**\n", regularUsers));
        sb.append(String.format("- **Admin Accounts (`ADMIN`)**: **%d**\n\n", admins));

        if (users != null && !users.isEmpty()) {
            sb.append("| User ID | Full Name | Email | Role |\n");
            sb.append("| :---: | :--- | :--- | :---: |\n");
            for (int i = 0; i < Math.min(users.size(), 6); i++) {
                Map<String, Object> u = users.get(i);
                sb.append(String.format("| `#%s` | %s | `%s` | `%s` |\n",
                        u.get("id"), u.get("name"), u.get("email"), u.get("role")));
            }
            if (users.size() > 6) {
                sb.append(String.format("\n*...and %d more registered users.*", users.size() - 6));
            }
        }
        return sb.toString();
    }

    private String buildAdminRevenueResponse(Map<String, Object> ctx) {
        BigDecimal totalRevenue = (BigDecimal) ctx.get("systemTotalRevenue");
        @SuppressWarnings("unchecked")
        List<PaymentResponse> allPayments = (List<PaymentResponse>) ctx.get("systemAllPayments");
        int txnCount = allPayments != null ? allPayments.size() : 0;
        BigDecimal arpu = (BigDecimal) ctx.get("systemArpu");

        StringBuilder sb = new StringBuilder("💰 **Platform Financial & Revenue Analytics (Admin View)**:\n\n");
        sb.append(String.format("- **Gross Platform Revenue**: **₹%s**\n", totalRevenue != null ? totalRevenue : BigDecimal.ZERO));
        sb.append(String.format("- **Total Completed Transactions**: **%d**\n", txnCount));
        if (arpu != null && arpu.compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format("- **Average Revenue Per User (ARPU)**: **₹%s**\n", arpu));
        }
        sb.append("- **Payment Gateway Status**: `MOCK_SUCCESS` (100% processing reliability)\n\n");

        if (allPayments != null && !allPayments.isEmpty()) {
            sb.append("#### Recent Payment Transactions:\n");
            sb.append("| Invoice | User | Amount | Transaction Reference | Date |\n");
            sb.append("| :--- | :---: | :--- | :--- | :--- |\n");
            for (int i = 0; i < Math.min(allPayments.size(), 4); i++) {
                PaymentResponse p = allPayments.get(i);
                String dateStr = p.getPaymentDate() != null ? p.getPaymentDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) : "N/A";
                sb.append(String.format("| `INV-%d` | User #%d | **₹%s** | `%s` | %s |\n",
                        p.getPaymentId(), p.getUserId(), p.getAmount(), p.getTransactionReference(), dateStr));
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
        String retentionRate = (String) ctx.get("systemRetentionRate");

        return "📊 **SubTrack System Health & Executive Overview**:\n\n"
                + String.format("- **Total Registered Users**: **%s**\n", totalUsers != null ? totalUsers : 0)
                + String.format("- **Gross Platform Revenue**: **₹%s**\n", revenue != null ? revenue : BigDecimal.ZERO)
                + String.format("- **Total Subscriptions Created**: **%s**\n", total != null ? total : 0)
                + String.format("  - 🟢 **Active**: %s\n", active != null ? active : 0)
                + String.format("  - 🔴 **Expired**: %s\n", expired != null ? expired : 0)
                + String.format("  - ⚪ **Cancelled**: %s\n", cancelled != null ? cancelled : 0)
                + String.format("- **Platform Active Retention**: **%s**\n\n", retentionRate != null ? retentionRate : "N/A")
                + "⚡ **System Automation**: The background expiry cron job runs automatically every 6 hours (`@Scheduled(cron = \"0 0 */6 * * *\")`) to evaluate renewals and notify customers.";
    }

    private String buildSmartOverviewResponse(String role, Map<String, Object> ctx) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        String userName = (String) ctx.getOrDefault("userName", "there");

        if (isAdmin) {
            return "🤖 **SubTrack AI Admin Assistant**\n\n"
                    + "Here is an executive snapshot of your platform:\n\n"
                    + "- **Registered Users**: " + ctx.get("systemTotalUsers") + "\n"
                    + "- **Active Subscriptions**: " + ctx.get("systemActiveSubscriptions") + "\n"
                    + "- **Total Revenue Collected**: ₹" + ctx.get("systemTotalRevenue") + "\n\n"
                    + "Ask me about **revenue**, **user demographics**, or **subscription statistics**!";
        } else {
            @SuppressWarnings("unchecked")
            List<SubscriptionResponse> activeSubs = (List<SubscriptionResponse>) ctx.get("activeSubscriptions");
            int activeCount = (activeSubs != null) ? activeSubs.size() : 0;
            BigDecimal totalSpent = (BigDecimal) ctx.get("totalSpent");

            return String.format("🤖 **SubTrack AI Assistant Overview**\n\n"
                    + "Hello **%s**! Here is your current account snapshot:\n\n"
                    + "- **Active Subscriptions**: **%d**\n"
                    + "- **Total Lifetime Spend**: **₹%s**\n"
                    + "- **Unread Notification Alerts**: **%s**\n\n"
                    + "Ask me about your **renewal dates**, **invoices**, or **plan comparisons**!",
                    userName,
                    activeCount,
                    totalSpent != null ? totalSpent : BigDecimal.ZERO,
                    ctx.get("unreadNotificationsCount"));
        }
    }
}
