import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { sendAiMessage, getAiStatus } from '../api/ai';
import AiMessageContent from './AiMessageContent';
import {
  Bot,
  Sparkles,
  Send,
  X,
  RefreshCw,
  Zap,
  CheckCircle2,
  Shield,
  User,
  ExternalLink,
  Copy,
  Check
} from 'lucide-react';
import { Link } from 'react-router-dom';

export default function AiChatWidget() {
  const { user } = useAuth();
  const { isDark } = useTheme();
  const [isOpen, setIsOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [aiStatus, setAiStatus] = useState(null);
  const [suggestions, setSuggestions] = useState([]);
  const [copiedId, setCopiedId] = useState(null);
  const messagesEndRef = useRef(null);

  const isAdmin = user && user.role === 'ADMIN';

  // Initialize greeting on first load or when user logs in
  useEffect(() => {
    if (user) {
      const defaultSuggestions = isAdmin
        ? [
            'How many users are registered?',
            'Show platform revenue report',
            'Subscription health breakdown',
            'Available catalog plans'
          ]
        : [
            'What are my active subscriptions?',
            'When is my next renewal date?',
            'Show my payment invoices',
            'Which plan offers the best value?'
          ];

      setSuggestions(defaultSuggestions);

      setMessages([
        {
          id: 1,
          sender: 'assistant',
          text: `👋 **Hello ${user.name || 'there'}!**\n\nI am your **SubTrack AI Assistant**.\n\nI have real-time access to your ${
            isAdmin
              ? 'platform analytics, users, and revenue reports'
              : 'active subscriptions, renewal dates, invoices, and plans'
          }.\n\nHow can I help you today?`,
          timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
          aiEngine: 'SubTrack Smart Assistant'
        }
      ]);

      // Check live AI engine status
      getAiStatus().then((res) => setAiStatus(res)).catch(() => {});
    }
  }, [user, isAdmin]);

  // Scroll to bottom when messages update
  useEffect(() => {
    if (isOpen) {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, isOpen]);

  if (!user) return null; // Only available for logged-in users/admins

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
        text: '⚠️ Sorry, I encountered an issue connecting to the assistant. Please try again.',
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
        text: 'Chat cleared. Ask me anything about your SubTrack account!',
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        aiEngine: 'SubTrack Smart Assistant'
      }
    ]);
  };

  const copyToClipboard = (id, text) => {
    navigator.clipboard.writeText(text);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  return (
    <>
      {/* Floating Action Button */}
      {!isOpen && (
        <button
          onClick={() => setIsOpen(true)}
          className="ai-floating-trigger"
          style={{
            position: 'fixed',
            bottom: '24px',
            right: '24px',
            zIndex: 999,
            display: 'flex',
            alignItems: 'center',
            gap: '10px',
            padding: '12px 20px',
            borderRadius: '9999px',
            background: 'linear-gradient(135deg, #0284c7 0%, #6366f1 100%)',
            color: '#ffffff',
            boxShadow: '0 10px 30px rgba(2, 132, 199, 0.45), 0 0 20px rgba(99, 102, 241, 0.3)',
            border: '1px solid rgba(255, 255, 255, 0.25)',
            cursor: 'pointer',
            transition: 'all 0.3s cubic-bezier(0.16, 1, 0.3, 1)',
            fontWeight: 700,
            fontSize: '0.9rem'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.transform = 'translateY(-3px) scale(1.03)')}
          onMouseLeave={(e) => (e.currentTarget.style.transform = 'translateY(0) scale(1)')}
        >
          <div style={{ position: 'relative' }}>
            <Bot size={20} />
            <span
              style={{
                position: 'absolute',
                top: '-2px',
                right: '-2px',
                width: '8px',
                height: '8px',
                borderRadius: '50%',
                background: '#10b981',
                boxShadow: '0 0 8px #10b981'
              }}
            />
          </div>
          <span>AI Assistant</span>
          <Sparkles size={14} style={{ color: '#fef08a' }} />
        </button>
      )}

      {/* Floating Chat Modal */}
      {isOpen && (
        <div
          className="ai-modal-window"
          style={{
            position: 'fixed',
            bottom: '24px',
            right: '24px',
            width: '450px',
            maxWidth: 'calc(100vw - 32px)',
            height: '640px',
            maxHeight: 'calc(100vh - 48px)',
            zIndex: 1000,
            animation: 'fadeInUp 0.3s cubic-bezier(0.16, 1, 0.3, 1)'
          }}
        >
          {/* Header */}
          <div
            style={{
              padding: '14px 18px',
              borderBottom: isDark ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid #e2e8f0',
              background: isDark
                ? 'linear-gradient(180deg, rgba(30, 41, 59, 0.8) 0%, rgba(15, 23, 42, 0.6) 100%)'
                : 'linear-gradient(180deg, #f8fafc 0%, #ffffff 100%)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between'
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
              <div
                style={{
                  width: '36px',
                  height: '36px',
                  borderRadius: '10px',
                  background: 'linear-gradient(135deg, #0284c7, #6366f1)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  boxShadow: '0 4px 12px rgba(2, 132, 199, 0.35)'
                }}
              >
                <Bot size={19} color="#ffffff" />
              </div>
              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                  <span style={{ fontWeight: 800, fontSize: '0.94rem', color: isDark ? '#f8fafc' : '#0f172a' }}>
                    SubTrack AI
                  </span>
                  <span
                    style={{
                      fontSize: '0.65rem',
                      padding: '2px 7px',
                      borderRadius: '999px',
                      background: isAdmin ? (isDark ? 'rgba(239, 68, 68, 0.2)' : '#fee2e2') : (isDark ? 'rgba(56, 189, 248, 0.2)' : '#e0f2fe'),
                      color: isAdmin ? '#ef4444' : (isDark ? '#38bdf8' : '#0284c7'),
                      fontWeight: 800
                    }}
                  >
                    {isAdmin ? 'ADMIN' : 'COPILOT'}
                  </span>
                </div>
                <div style={{ fontSize: '0.7rem', color: isDark ? '#94a3b8' : '#64748b', display: 'flex', alignItems: 'center', gap: '4px' }}>
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#10b981' }} />
                  {aiStatus?.activeEngine || 'Active & Live Connected'}
                </div>
              </div>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: '4px' }}>
              <Link
                to="/assistant"
                title="Open Fullscreen Assistant Page"
                style={{
                  color: isDark ? '#94a3b8' : '#64748b',
                  padding: '6px',
                  borderRadius: '8px',
                  display: 'flex',
                  alignItems: 'center',
                  textDecoration: 'none'
                }}
              >
                <ExternalLink size={15} />
              </Link>
              <button
                onClick={clearChat}
                title="Clear conversation"
                style={{
                  background: 'transparent',
                  border: 'none',
                  color: isDark ? '#94a3b8' : '#64748b',
                  cursor: 'pointer',
                  padding: '6px',
                  borderRadius: '8px',
                  display: 'flex',
                  alignItems: 'center'
                }}
              >
                <RefreshCw size={15} />
              </button>
              <button
                onClick={() => setIsOpen(false)}
                title="Close"
                style={{
                  background: 'transparent',
                  border: 'none',
                  color: isDark ? '#94a3b8' : '#64748b',
                  cursor: 'pointer',
                  padding: '6px',
                  borderRadius: '8px',
                  display: 'flex',
                  alignItems: 'center'
                }}
              >
                <X size={18} />
              </button>
            </div>
          </div>

          {/* Messages Area */}
          <div
            style={{
              flex: 1,
              padding: '16px',
              overflowY: 'auto',
              display: 'flex',
              flexDirection: 'column',
              gap: '14px',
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
                      gap: '8px',
                      flexDirection: isUser ? 'row-reverse' : 'row',
                      maxWidth: '92%'
                    }}
                  >
                    {/* Avatar */}
                    <div
                      style={{
                        width: '28px',
                        height: '28px',
                        borderRadius: '8px',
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
                      {isUser ? <User size={14} color="#0284c7" /> : <Bot size={14} color="#6366f1" />}
                    </div>

                    {/* Bubble */}
                    <div className={isUser ? 'ai-bubble-user' : 'ai-bubble-assistant'}>
                      {isUser ? (
                        <p style={{ margin: 0, color: '#ffffff' }}>{msg.text}</p>
                      ) : (
                        <AiMessageContent content={msg.text} isDark={isDark} />
                      )}

                      {/* Footer Metadata */}
                      <div
                        style={{
                          fontSize: '0.68rem',
                          color: isUser ? 'rgba(255, 255, 255, 0.75)' : (isDark ? '#64748b' : '#94a3b8'),
                          marginTop: '6px',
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
                              fontSize: '0.68rem',
                              borderRadius: '4px'
                            }}
                          >
                            {copiedId === msg.id ? (
                              <>
                                <Check size={11} /> Copied!
                              </>
                            ) : (
                              <>
                                <Copy size={11} /> Copy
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
              <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                <div
                  style={{
                    width: '28px',
                    height: '28px',
                    borderRadius: '8px',
                    background: isDark ? 'rgba(99, 102, 241, 0.25)' : '#ede9fe',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center'
                  }}
                >
                  <Bot size={14} color="#6366f1" />
                </div>
                <div
                  style={{
                    padding: '10px 14px',
                    borderRadius: '16px',
                    background: isDark ? 'rgba(30, 41, 59, 0.85)' : '#ffffff',
                    border: isDark ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid #e2e8f0',
                    display: 'flex',
                    gap: '5px',
                    alignItems: 'center',
                    boxShadow: isDark ? 'none' : '0 2px 8px -2px rgba(15, 23, 42, 0.06)'
                  }}
                >
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#0284c7', animation: 'bounce 1s infinite' }} />
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#6366f1', animation: 'bounce 1s infinite 0.2s' }} />
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#a855f7', animation: 'bounce 1s infinite 0.4s' }} />
                  <span style={{ fontSize: '0.75rem', color: isDark ? '#94a3b8' : '#64748b', marginLeft: '4px' }}>Thinking...</span>
                </div>
              </div>
            )}
            <div ref={messagesEndRef} />
          </div>

          {/* Quick Suggestions Chips */}
          {suggestions && suggestions.length > 0 && (
            <div
              style={{
                padding: '8px 14px',
                borderTop: isDark ? '1px solid rgba(255, 255, 255, 0.06)' : '1px solid #e2e8f0',
                background: isDark ? 'rgba(15, 23, 42, 0.7)' : '#f8fafc',
                overflowX: 'auto',
                whiteSpace: 'nowrap',
                display: 'flex',
                gap: '8px'
              }}
            >
              {suggestions.map((sug, sIdx) => (
                <button
                  key={sIdx}
                  onClick={() => handleSend(sug)}
                  disabled={loading}
                  className="ai-suggestion-chip"
                >
                  <Sparkles size={11} style={{ opacity: 0.8 }} />
                  {sug}
                </button>
              ))}
            </div>
          )}

          {/* Input Box */}
          <div
            style={{
              padding: '12px 14px',
              borderTop: isDark ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid #e2e8f0',
              background: isDark ? 'rgba(30, 41, 59, 0.6)' : '#ffffff',
              display: 'flex',
              gap: '8px',
              alignItems: 'center'
            }}
          >
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyPress}
              placeholder={isAdmin ? 'Ask about users, revenue, subscriptions...' : 'Ask about plans, expiries, invoices...'}
              disabled={loading}
              className="ai-chat-input"
            />
            <button
              onClick={() => handleSend()}
              disabled={!input.trim() || loading}
              style={{
                width: '38px',
                height: '38px',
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
                boxShadow: !input.trim() || loading ? 'none' : '0 4px 12px rgba(2, 132, 199, 0.35)'
              }}
            >
              <Send size={15} />
            </button>
          </div>
        </div>
      )}
    </>
  );
}
