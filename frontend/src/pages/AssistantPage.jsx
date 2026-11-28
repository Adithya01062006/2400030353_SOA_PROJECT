import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { sendAiMessage, getAiStatus } from '../api/ai';
import AiMessageContent from '../components/AiMessageContent';
import {
  Bot,
  Sparkles,
  Send,
  RefreshCw,
  Zap,
  Shield,
  User,
  Clock,
  CreditCard,
  Package,
  Users,
  BarChart3,
  CheckCircle2,
  AlertTriangle,
  HelpCircle,
  ExternalLink,
  Copy,
  Check
} from 'lucide-react';
import { Link } from 'react-router-dom';

export default function AssistantPage() {
  const { user } = useAuth();
  const { isDark } = useTheme();
  const isAdmin = user && user.role === 'ADMIN';

  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [aiStatus, setAiStatus] = useState(null);
  const [suggestions, setSuggestions] = useState([]);
  const [copiedId, setCopiedId] = useState(null);
  const messagesEndRef = useRef(null);

  useEffect(() => {
    if (user) {
      const initialSuggestions = isAdmin
        ? [
            'How many users are registered?',
            'Show platform revenue report',
            'Subscription statistics breakdown',
            'Which plan offers the best value?',
            'Recent system broadcasts'
          ]
        : [
            'What are my active subscriptions?',
            'When is my next renewal date?',
            'Which plan offers the best value?',
            'Show my payment invoices',
            'How do I cancel or renew?'
          ];

      setSuggestions(initialSuggestions);

      setMessages([
        {
          id: 1,
          sender: 'assistant',
          text: `👋 **Welcome to SubTrack AI Copilot, ${user.name || 'User'}!**\n\nI am your dedicated AI Subscription & Billing Assistant. I pull live, real-time data directly from SubTrack's microservices.\n\n${
            isAdmin
              ? '🔑 **Admin Mode Active**: You can ask for platform-wide metrics, user statistics, revenue breakdowns, and plan analytics.'
              : '🔒 **User Mode Active**: You have secure access to your personal subscriptions, expiry alerts, invoices, and plan catalogs.'
          }\n\nSelect a topic below or type your question!`,
          timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
          aiEngine: 'SubTrack AI Engine'
        }
      ]);

      getAiStatus().then((res) => setAiStatus(res)).catch(() => {});
    }
  }, [user, isAdmin]);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const handleSend = async (queryText) => {
    const textToSend = queryText || input;
    if (!textToSend.trim() || loading) return;

    const userMsg = {
      id: Date.now(),
      sender: 'user',
      text: textToSend.trim(),
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
    };

    const newHistory = [...messages, userMsg];
    setMessages(newHistory);
    setInput('');
    setLoading(true);

    try {
      const response = await sendAiMessage(userMsg.text, newHistory);
      const assistantMsg = {
        id: Date.now() + 1,
        sender: 'assistant',
        text: response.reply,
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        aiEngine: response.aiEngine || 'SubTrack AI'
      };
      setMessages((prev) => [...prev, assistantMsg]);
      if (response.suggestions && response.suggestions.length > 0) {
        setSuggestions(response.suggestions);
      }
    } catch (err) {
      const errorMsg = {
        id: Date.now() + 1,
        sender: 'assistant',
        text: '⚠️ An error occurred while communicating with the Assistant. Please try again.',
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        aiEngine: 'Error Handler'
      };
      setMessages((prev) => [...prev, errorMsg]);
    } finally {
      setLoading(false);
    }
  };

  const handleKeyPress = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSend();
    }
  };

  const clearChat = () => {
    setMessages([
      {
        id: Date.now(),
        sender: 'assistant',
        text: 'Conversation history cleared. How can I assist you with SubTrack today?',
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        aiEngine: 'SubTrack AI'
      }
    ]);
  };

  const copyToClipboard = (id, text) => {
    navigator.clipboard.writeText(text);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  return (
    <div className="container" style={{ paddingTop: '32px', paddingBottom: '60px', minHeight: 'calc(100vh - 80px)' }}>
      {/* Top Banner */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '16px', marginBottom: '28px' }}>
        <div>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
              padding: '4px 14px',
              borderRadius: '999px',
              background: isDark ? 'rgba(56, 189, 248, 0.12)' : '#e0f2fe',
              border: isDark ? '1px solid rgba(56, 189, 248, 0.3)' : '1px solid #bae6fd',
              color: isDark ? '#38bdf8' : '#0284c7',
              fontSize: '0.75rem',
              fontWeight: 800,
              marginBottom: '8px'
            }}
          >
            <Sparkles size={14} /> AI SUBSCRIPTION COPILOT
          </div>
          <h1 style={{ fontSize: '2.2rem', fontWeight: 900, color: isDark ? '#f8fafc' : '#0f172a', margin: 0, letterSpacing: '-0.02em' }}>
            SubTrack <span className="gradient-text">AI Assistant</span>
          </h1>
          <p style={{ color: isDark ? '#94a3b8' : '#475569', fontSize: '0.95rem', marginTop: '6px' }}>
            Ask natural language questions about your subscriptions, renewal dates, invoices, or platform reports.
          </p>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
          <button
            onClick={clearChat}
            className="btn btn-outline-blue"
            style={{ padding: '10px 18px', fontSize: '0.85rem' }}
          >
            <RefreshCw size={14} /> Clear History
          </button>
        </div>
      </div>

      {/* Main Split Grid */}
      <div style={{ display: 'grid', gridTemplateColumns: '320px 1fr', gap: '24px', alignItems: 'start' }}>
        {/* Left Column: Context, Model Status & Quick Prompts */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          {/* AI Engine Status Card */}
          <div className="card-glass" style={{ padding: '20px' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', marginBottom: '14px' }}>
              <div style={{ width: '36px', height: '36px', borderRadius: '10px', background: 'linear-gradient(135deg, #0284c7, #6366f1)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                <Zap size={18} color="#ffffff" />
              </div>
              <div>
                <div style={{ fontWeight: 800, fontSize: '0.9rem', color: isDark ? '#f8fafc' : '#0f172a' }}>AI Engine Status</div>
                <div style={{ fontSize: '0.72rem', color: '#10b981', display: 'flex', alignItems: 'center', gap: '4px', fontWeight: 600 }}>
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#10b981', display: 'inline-block' }} />
                  Operational (Zero Downtime)
                </div>
              </div>
            </div>

            <div
              style={{
                background: isDark ? 'rgba(0, 0, 0, 0.25)' : '#f8fafc',
                border: isDark ? '1px solid rgba(255, 255, 255, 0.05)' : '1px solid #e2e8f0',
                borderRadius: '12px',
                padding: '12px',
                fontSize: '0.78rem',
                display: 'flex',
                flexDirection: 'column',
                gap: '8px'
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: isDark ? '#94a3b8' : '#64748b' }}>Primary Model:</span>
                <span style={{ color: '#0284c7', fontWeight: 700 }}>{aiStatus?.ollamaModel || 'llama3 (Ollama)'}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: isDark ? '#94a3b8' : '#64748b' }}>Local Ollama:</span>
                <span style={{ color: aiStatus?.ollamaOnline ? '#10b981' : '#f59e0b', fontWeight: 700 }}>
                  {aiStatus?.ollamaOnline ? 'Connected' : 'Offline (Fallback Active)'}
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: isDark ? '#94a3b8' : '#64748b' }}>Fallback Engine:</span>
                <span style={{ color: '#10b981', fontWeight: 700 }}>Active (Live Microservices)</span>
              </div>
            </div>
          </div>

          {/* Quick Prompts Box */}
          <div className="card-glass" style={{ padding: '20px' }}>
            <div style={{ fontWeight: 800, fontSize: '0.9rem', color: isDark ? '#f8fafc' : '#0f172a', marginBottom: '12px', display: 'flex', alignItems: 'center', gap: '8px' }}>
              <HelpCircle size={16} color="#0284c7" />
              Suggested Questions
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
              {(isAdmin
                ? [
                    'How many users are registered?',
                    'Show platform revenue report',
                    'Subscription statistics breakdown',
                    'Which plan offers the best value?',
                    'Recent system broadcasts'
                  ]
                : [
                    'What are my active subscriptions?',
                    'When is my next renewal date?',
                    'Which plan offers the best value?',
                    'Show my payment invoices',
                    'How do I cancel or renew?'
                  ]
              ).map((q, idx) => (
                <button
                  key={idx}
                  onClick={() => handleSend(q)}
                  disabled={loading}
                  className="ai-suggestion-chip"
                  style={{ width: '100%', justifyContent: 'flex-start', textAlign: 'left', padding: '8px 12px' }}
                >
                  <Sparkles size={12} style={{ opacity: 0.7, flexShrink: 0 }} />
                  <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{q}</span>
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Right Column: Full-Height Chat Window */}
        <div
          className="ai-modal-window"
          style={{
            height: '700px',
            display: 'flex',
            flexDirection: 'column'
          }}
        >
          {/* Messages Area */}
          <div
            style={{
              flex: 1,
              padding: '20px',
              overflowY: 'auto',
              display: 'flex',
              flexDirection: 'column',
              gap: '16px',
              background: isDark ? 'transparent' : '#f8fafc'
            }}
          >
            {messages.map((msg) => {
              const isUser = msg.sender === 'user';
              return (
                <div
                  key={msg.id}
                  style={{
                    display: 'flex',
                    flexDirection: 'column',
                    alignItems: isUser ? 'flex-end' : 'flex-start',
                    maxWidth: '100%'
                  }}
                >
                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'flex-start',
                      gap: '12px',
                      flexDirection: isUser ? 'row-reverse' : 'row',
                      maxWidth: '85%'
                    }}
                  >
                    <div
                      style={{
                        width: '34px',
                        height: '34px',
                        borderRadius: '10px',
                        background: isUser
                          ? (isDark ? 'rgba(56, 189, 248, 0.2)' : '#e0f2fe')
                          : (isDark ? 'rgba(99, 102, 241, 0.25)' : '#ede9fe'),
                        border: isUser
                          ? (isDark ? '1px solid rgba(56, 189, 248, 0.4)' : '1px solid #bae6fd')
                          : (isDark ? '1px solid rgba(99, 102, 241, 0.4)' : '1px solid #ddd6fe'),
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        flexShrink: 0
                      }}
                    >
                      {isUser ? <User size={16} color="#0284c7" /> : <Bot size={16} color="#6366f1" />}
                    </div>

                    <div className={isUser ? 'ai-bubble-user' : 'ai-bubble-assistant'}>
                      {isUser ? (
                        <p style={{ margin: 0, color: '#ffffff' }}>{msg.text}</p>
                      ) : (
                        <AiMessageContent content={msg.text} isDark={isDark} />
                      )}

                      <div
                        style={{
                          fontSize: '0.7rem',
                          color: isUser ? 'rgba(255, 255, 255, 0.75)' : (isDark ? '#64748b' : '#94a3b8'),
                          marginTop: '8px',
                          display: 'flex',
                          alignItems: 'center',
                          gap: '8px',
                          justifyContent: isUser ? 'flex-end' : 'space-between'
                        }}
                      >
                        <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                          <span>{msg.timestamp}</span>
                          {msg.aiEngine && <span>• {msg.aiEngine}</span>}
                        </div>

                        {!isUser && (
                          <button
                            onClick={() => copyToClipboard(msg.id, msg.text)}
                            title="Copy reply text"
                            style={{
                              background: 'transparent',
                              border: 'none',
                              color: copiedId === msg.id ? '#10b981' : (isDark ? '#64748b' : '#94a3b8'),
                              cursor: 'pointer',
                              display: 'inline-flex',
                              alignItems: 'center',
                              gap: '3px',
                              padding: '2px 4px',
                              fontSize: '0.7rem',
                              borderRadius: '4px'
                            }}
                          >
                            {copiedId === msg.id ? (
                              <>
                                <Check size={12} /> Copied!
                              </>
                            ) : (
                              <>
                                <Copy size={12} /> Copy
                              </>
                            )}
                          </button>
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              );
            })}

            {loading && (
              <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                <div style={{ width: '34px', height: '34px', borderRadius: '10px', background: isDark ? 'rgba(99, 102, 241, 0.25)' : '#ede9fe', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                  <Bot size={16} color="#6366f1" />
                </div>
                <div
                  style={{
                    padding: '12px 18px',
                    borderRadius: '16px',
                    background: isDark ? 'rgba(30, 41, 59, 0.85)' : '#ffffff',
                    border: isDark ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid #e2e8f0',
                    display: 'flex',
                    gap: '6px',
                    alignItems: 'center',
                    boxShadow: isDark ? 'none' : '0 2px 8px -2px rgba(15, 23, 42, 0.06)'
                  }}
                >
                  <span style={{ fontSize: '0.85rem', color: isDark ? '#94a3b8' : '#64748b', marginRight: '6px' }}>SubTrack AI is analyzing</span>
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#0284c7', animation: 'bounce 1s infinite' }} />
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#6366f1', animation: 'bounce 1s infinite 0.2s' }} />
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#a855f7', animation: 'bounce 1s infinite 0.4s' }} />
                </div>
              </div>
            )}
            <div ref={messagesEndRef} />
          </div>

          {/* Quick Suggestions Pills */}
          {suggestions && suggestions.length > 0 && (
            <div
              style={{
                padding: '10px 20px',
                borderTop: isDark ? '1px solid rgba(255, 255, 255, 0.06)' : '1px solid #e2e8f0',
                background: isDark ? 'rgba(15, 23, 42, 0.7)' : '#f8fafc',
                overflowX: 'auto',
                whiteSpace: 'nowrap',
                display: 'flex',
                gap: '10px'
              }}
            >
              {suggestions.map((sug, sIdx) => (
                <button
                  key={sIdx}
                  onClick={() => handleSend(sug)}
                  disabled={loading}
                  className="ai-suggestion-chip"
                >
                  <Sparkles size={12} style={{ opacity: 0.8 }} />
                  {sug}
                </button>
              ))}
            </div>
          )}

          {/* Chat Input Bar */}
          <div
            style={{
              padding: '16px 20px',
              borderTop: isDark ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid #e2e8f0',
              background: isDark ? 'rgba(30, 41, 59, 0.6)' : '#ffffff',
              display: 'flex',
              gap: '12px',
              alignItems: 'center'
            }}
          >
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyPress}
              placeholder={
                isAdmin
                  ? 'Ask about registered users, platform revenue, subscription statistics...'
                  : 'Ask about your plans, renewal countdown, invoices, payment history...'
              }
              disabled={loading}
              className="ai-chat-input"
            />
            <button
              onClick={() => handleSend()}
              disabled={!input.trim() || loading}
              style={{
                width: '42px',
                height: '42px',
                borderRadius: '50%',
                background: !input.trim() || loading
                  ? (isDark ? 'rgba(255, 255, 255, 0.1)' : '#e2e8f0')
                  : 'linear-gradient(135deg, #0284c7, #2563eb)',
                border: 'none',
                color: !input.trim() || loading ? '#94a3b8' : '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: !input.trim() || loading ? 'not-allowed' : 'pointer',
                transition: 'all 0.2s',
                flexShrink: 0,
                boxShadow: !input.trim() || loading ? 'none' : '0 4px 15px rgba(2, 132, 199, 0.4)'
              }}
            >
              <Send size={18} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
