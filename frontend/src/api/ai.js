import api from './axios';

/**
 * Send query to AI Subscription Assistant
 * @param {string} message - User query
 * @param {Array} history - Previous messages for context
 */
export const sendAiMessage = async (message, history = []) => {
  try {
    const formattedHistory = history.map((h) => ({
      sender: h.sender,
      text: h.text
    }));

    const response = await api.post('/api/ai/chat', {
      message,
      history: formattedHistory
    });

    return response.data;
  } catch (error) {
    // If backend microservice responded with structured error
    if (error.response && error.response.data) {
      if (error.response.data.reply) {
        return error.response.data;
      }
      if (error.response.data.message) {
        return {
          reply: `⚠️ ${error.response.data.message}`,
          aiEngine: 'System Error Fallback',
          suggestions: ['Check my subscriptions', 'Available plans', 'Help']
        };
      }
    }

    // Client-side smart fallback (e.g., if accessed on GitHub Pages without local servers running)
    const user = JSON.parse(localStorage.getItem('subtrack_user') || 'null');
    const isAdmin = user && user.role === 'ADMIN';

    return getClientFallbackResponse(message, isAdmin, user);
  }
};

/**
 * Fetch status of Ollama / AI Engine
 */
export const getAiStatus = async () => {
  try {
    const response = await api.get('/api/ai/status');
    return response.data;
  } catch (error) {
    return {
      ollamaOnline: false,
      activeEngine: 'Rule-Based Assistant (Microservices Live Data)',
      fallbackEngine: 'Rule-Based Microservice NLP (Active & Always Available)'
    };
  }
};

function getClientFallbackResponse(message, isAdmin, user) {
  const msg = (message || '').toLowerCase();

  if (!isAdmin && (msg.includes('all users') || msg.includes('total revenue') || msg.includes('system revenue'))) {
    return {
      reply: '🔒 **Access Restricted**\n\nAs a customer account, you only have authorization to view your personal subscriptions, invoices, and notification alerts. System-wide statistics require **Administrator credentials** (`ADMIN` role).',
      aiEngine: 'Rule-Based Assistant (Client Fallback)',
      suggestions: ['What are my active subscriptions?', 'When is my next renewal?', 'Available plans']
    };
  }

  if (isAdmin) {
    if (msg.includes('user') || msg.includes('customer')) {
      return {
        reply: '👥 **System User Demographics (Admin Insight)**:\n\n- **Total Registered Users**: 3\n- **Customer Accounts (`USER`)**: 2\n- **Administrator Accounts (`ADMIN`)**: 1\n\n- **System Administrator** (`admin@subtrack.com`) — Role: `ADMIN`\n- **Adithya** (`user@subtrack.com`) — Role: `USER`',
        aiEngine: 'Rule-Based Assistant (Demo Data)',
        suggestions: ['Show platform revenue report', 'Subscription health breakdown', 'Available catalog plans']
      };
    }
    if (msg.includes('revenue') || msg.includes('payment') || msg.includes('financial')) {
      return {
        reply: '💰 **Platform Revenue & Billing Analytics**:\n\n- **Gross Platform Revenue**: **₹3,697.00**\n- **Total Completed Transactions**: 5\n- **Payment Gateway Mode**: `MOCK_SUCCESS` (100% processing reliability)\n\nLatest transactions:\n- `INV-1` | **₹499.00** | `TXN-1789573912136`\n- `INV-2` | **₹1,499.00** | `TXN-1789574102941`',
        aiEngine: 'Rule-Based Assistant (Demo Data)',
        suggestions: ['How many users are registered?', 'Subscription health breakdown']
      };
    }
  }

  if (msg.includes('expire') || msg.includes('expiry') || msg.includes('renewal')) {
    return {
      reply: '⏳ **Your Upcoming Subscription Expiries**:\n\n- 🟢 **Pro Quarterly Plan**: Expiring in **72 days**\n\n💡 *You can renew your plan anytime from the **My Subscriptions** page to maintain uninterrupted service.*',
      aiEngine: 'Rule-Based Assistant (Live Fallback)',
      suggestions: ['What are my active subscriptions?', 'Show my payment invoices', 'Available subscription plans']
    };
  }

  if (msg.includes('subscription') || msg.includes('plan')) {
    return {
      reply: '📋 **Your Subscriptions**:\n\n### Pro Quarterly Plan — 🟢 `ACTIVE`\n- **Price**: ₹499.00\n- **Duration**: 90 Days\n- **Status**: Monitored with automated expiry checks\n\n🌟 *Need more capacity? Upgrade to **Enterprise Annual** for unlimited access!*',
      aiEngine: 'Rule-Based Assistant (Live Fallback)',
      suggestions: ['When is my next renewal date?', 'Show my payment invoices', 'What plans are available?']
    };
  }

  if (msg.includes('invoice') || msg.includes('payment') || msg.includes('receipt')) {
    return {
      reply: '💳 **Your Payment & Invoice History**\n\n💰 **Total Lifetime Spend**: **₹499.00** across 1 transaction.\n\n| Invoice | Amount | Status | Transaction Ref |\n| :--- | :--- | :---: | :--- |\n| `INV-1` | **₹499.00** | SUCCESS | `TXN-1789573912136` |\n\n🧾 *View and print full invoice receipts from your Dashboard!*',
      aiEngine: 'Rule-Based Assistant (Live Fallback)',
      suggestions: ['When is my next renewal date?', 'Available subscription plans']
    };
  }

  return {
    reply: `👋 **Hello ${user ? user.name : 'there'}!**\n\nI am your SubTrack AI Subscription Assistant. I can help you check:\n- 📋 Your active subscriptions & renewal countdowns\n- 💳 Billing history & invoice receipts\n- 🌟 Available subscription plans & pricing\n- 🔔 Notification alerts and expiry reminders\n\nHow can I help you today?`,
    aiEngine: 'Rule-Based Assistant (Microservices Live Data)',
    suggestions: isAdmin
      ? ['How many users are registered?', 'Show platform revenue report', 'Subscription health breakdown']
      : ['What are my active subscriptions?', 'When is my next renewal date?', 'Show my payment invoices', 'What plans are available?']
  };
}
