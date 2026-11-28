import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { sendAiMessage, getAiStatus } from '../api/ai';
import { Bot, Sparkles, Send, X, Minimize2, RefreshCw, Zap, CheckCircle2, Shield, User, ExternalLink } from 'lucide-react';
import { Link } from 'react-router-dom';

export default function AiChatWidget() {
  const { user } = useAuth();
  const [isOpen, setIsOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [aiStatus, setAiStatus] = useState(null);
  const [suggestions, setSuggestions] = useState([]);
  const messagesEndRef = useRef(null);

  const isAdmin = user && user.role === 'ADMIN';

  // Initialize greeting on first load or when user logs in
  useEffect(() => {
    if (user) {
      const defaultSuggestions = isAdmin
        ? [
            'How many users are registered?',
            'Show platform revenue report',
            'Subscription statistics breakdown',
            'Available catalog plans'
          ]
        : [
            'What are my active subscriptions?',
            'When is my next renewal date?',
            'Show my payment invoices',
            'What plans are available?'
          ];

      setSuggestions(defaultSuggestions);

      setMessages([
        {
          id: 1,
          sender: 'assistant',
          text: `👋 **Hello ${user.name || 'there'}!**\n\nI am your **SubTrack AI Assistant**.\n\nI have real-time access to your ${isAdmin ? 'platform analytics, users, and revenue reports' : 'active subscriptions, renewal dates, invoices, and plans'}.\n\nHow can I help you today?`,
          timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
          aiEngine: 'SubTrack Smart Assistant'
        }
      ]);

      // Check live AI engine status
      getAiStatus().then((res) => setAiStatus(res)).catch(() => {});
    }
  }, [user]);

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
        text: `Chat cleared. Ask me anything about your SubTrack account!`,
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        aiEngine: 'SubTrack Smart Assistant'
      }
    ]);
  };

  // Simple Markdown-like formatter for clean typography
  const renderFormattedText = (content) => {
    if (!content) return null;
    const lines = content.split('\n');
    return lines.map((line, idx) => {
      // Headers
      if (line.startsWith('### ')) {
        return (
          <h4 key={idx} style={{ fontSize: '0.95rem', fontWeight: 800, color: '#38bdf8', marginTop: '8px', marginBottom: '4px' }}>
            {line.replace('### ', '')}
          </h4>
        );
      }
      if (line.startsWith('## ')) {
        return (
          <h3 key={idx} style={{ fontSize: '1.05rem', fontWeight: 800, color: '#f8fafc', marginTop: '10px', marginBottom: '6px' }}>
            {line.replace('## ', '')}
          </h3>
        );
      }
      // Bullet point
      if (line.startsWith('- ')) {
        const text = line.replace('- ', '');
        return (
          <div key={idx} style={{ display: 'flex', gap: '6px', alignItems: 'flex-start', margin: '3px 0' }}>
            <span style={{ color: '#38bdf8' }}>•</span>
            <span>{parseInlineStyles(text)}</span>
          </div>
        );
      }
      // Table rows
      if (line.startsWith('|')) {
        if (line.includes('---')) return null; // Skip markdown divider
        const cells = line.split('|').map((c) => c.trim()).filter((c) => c.length > 0);
        return (
          <div key={idx} style={{ display: 'grid', gridTemplateColumns: `repeat(${cells.length}, 1fr)`, gap: '8px', padding: '4px 0', borderBottom: '1px solid rgba(255,255,255,0.06)', fontSize: '0.8rem' }}>
            {cells.map((cell, cIdx) => (
              <span key={cIdx}>{parseInlineStyles(cell)}</span>
            ))}
          </div>
        );
      }
      // Empty line
      if (line.trim() === '') {
        return <div key={idx} style={{ height: '6px' }} />;
      }
      return <p key={idx} style={{ margin: '2px 0' }}>{parseInlineStyles(line)}</p>;
    });
  };

  const parseInlineStyles = (str) => {
    // Replace **bold**
    const parts = str.split(/(\*\*.*?\*\*|`.*?`)/g);
    return parts.map((part, i) => {
      if (part.startsWith('**') && part.endsWith('**')) {
        return <strong key={i} style={{ color: '#f8fafc', fontWeight: 700 }}>{part.slice(2, -2)}</strong>;
      }
      if (part.startsWith('`') && part.endsWith('`')) {
        return (
          <code key={i} style={{ background: 'rgba(56, 189, 248, 0.15)', color: '#38bdf8', padding: '1px 5px', borderRadius: '4px', fontSize: '0.82em' }}>
            {part.slice(1, -1)}
          </code>
        );
      }
      return part;
    });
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
            boxShadow: '0 10px 30px rgba(2, 132, 199, 0.5), 0 0 20px rgba(99, 102, 241, 0.3)',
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
          className="ai-modal-container"
          style={{
            position: 'fixed',
            bottom: '24px',
            right: '24px',
            width: '420px',
            maxWidth: 'calc(100vw - 32px)',
            height: '620px',
            maxHeight: 'calc(100vh - 48px)',
            borderRadius: '24px',
            background: 'rgba(15, 23, 42, 0.95)',
            backdropFilter: 'blur(20px)',
            WebkitBackdropFilter: 'blur(20px)',
            border: '1px solid rgba(56, 189, 248, 0.3)',
            boxShadow: '0 25px 60px rgba(0, 0, 0, 0.8), 0 0 40px rgba(2, 132, 199, 0.25)',
            display: 'flex',
            flexDirection: 'column',
            zIndex: 1000,
            overflow: 'hidden',
            animation: 'fadeInUp 0.3s ease-out'
          }}
        >
          {/* Header */}
          <div
            style={{
              padding: '16px 20px',
              borderBottom: '1px solid rgba(255, 255, 255, 0.08)',
              background: 'linear-gradient(180deg, rgba(30, 41, 59, 0.7) 0%, rgba(15, 23, 42, 0.5) 100%)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between'
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <div
                style={{
                  width: '38px',
                  height: '38px',
                  borderRadius: '12px',
                  background: 'linear-gradient(135deg, #0284c7, #6366f1)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  boxShadow: '0 0 15px rgba(56, 189, 248, 0.4)'
                }}
              >
                <Bot size={20} color="#ffffff" />
              </div>
              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                  <span style={{ fontWeight: 800, fontSize: '0.95rem', color: '#f8fafc' }}>SubTrack AI</span>
                  <span
                    style={{
                      fontSize: '0.65rem',
                      padding: '2px 6px',
                      borderRadius: '999px',
                      background: isAdmin ? 'rgba(239, 68, 68, 0.2)' : 'rgba(56, 189, 248, 0.2)',
                      color: isAdmin ? '#f87171' : '#38bdf8',
                      fontWeight: 700
                    }}
                  >
                    {isAdmin ? 'ADMIN' : 'USER'}
                  </span>
                </div>
                <div style={{ fontSize: '0.72rem', color: '#94a3b8', display: 'flex', alignItems: 'center', gap: '4px', marginTop: '1px' }}>
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#10b981' }} />
                  {aiStatus && aiStatus.ollamaOnline ? 'Ollama Local AI' : 'Smart Microservices Assistant'}
                </div>
              </div>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
              <Link
                to="/assistant"
                title="Open Dedicated Full Page"
                style={{
                  background: 'transparent',
                  border: 'none',
                  color: '#94a3b8',
                  cursor: 'pointer',
                  padding: '6px',
                  borderRadius: '8px',
                  display: 'flex',
                  alignItems: 'center',
                  transition: 'color 0.2s'
                }}
                onMouseEnter={(e) => (e.currentTarget.style.color = '#38bdf8')}
                onMouseLeave={(e) => (e.currentTarget.style.color = '#94a3b8')}
              >
                <ExternalLink size={16} />
              </Link>
              <button
                onClick={clearChat}
                title="Clear Chat History"
                style={{
                  background: 'transparent',
                  border: 'none',
                  color: '#94a3b8',
                  cursor: 'pointer',
                  padding: '6px',
                  borderRadius: '8px',
                  display: 'flex',
                  alignItems: 'center',
                  transition: 'color 0.2s'
                }}
                onMouseEnter={(e) => (e.currentTarget.style.color = '#e2e8f0')}
                onMouseLeave={(e) => (e.currentTarget.style.color = '#94a3b8')}
              >
                <RefreshCw size={15} />
              </button>
              <button
                onClick={() => setIsOpen(false)}
                title="Close"
                style={{
                  background: 'transparent',
                  border: 'none',
                  color: '#94a3b8',
                  cursor: 'pointer',
                  padding: '6px',
                  borderRadius: '8px',
                  display: 'flex',
                  alignItems: 'center',
                  transition: 'color 0.2s'
                }}
                onMouseEnter={(e) => (e.currentTarget.style.color = '#ef4444')}
                onMouseLeave={(e) => (e.currentTarget.style.color = '#94a3b8')}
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
              gap: '12px'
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
                      maxWidth: '88%'
                    }}
                  >
                    <div
                      style={{
                        width: '28px',
                        height: '28px',
                        borderRadius: '8px',
                        background: isUser ? 'rgba(56, 189, 248, 0.2)' : 'rgba(99, 102, 241, 0.25)',
                        border: isUser ? '1px solid rgba(56, 189, 248, 0.4)' : '1px solid rgba(99, 102, 241, 0.4)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        flexShrink: 0
                      }}
                    >
                      {isUser ? <User size={14} color="#38bdf8" /> : <Bot size={14} color="#818cf8" />}
                    </div>

                    <div
                      style={{
                        padding: '12px 14px',
                        borderRadius: isUser ? '16px 4px 16px 16px' : '4px 16px 16px 16px',
                        background: isUser
                          ? 'linear-gradient(135deg, #0284c7, #2563eb)'
                          : 'rgba(30, 41, 59, 0.85)',
                        border: isUser ? 'none' : '1px solid rgba(255, 255, 255, 0.08)',
                        color: '#f8fafc',
                        fontSize: '0.85rem',
                        lineHeight: 1.5,
                        boxShadow: isUser ? '0 4px 15px rgba(2, 132, 199, 0.3)' : 'none',
                        wordBreak: 'break-word'
                      }}
                    >
                      {isUser ? msg.text : renderFormattedText(msg.text)}

                      <div
                        style={{
                          fontSize: '0.65rem',
                          color: isUser ? 'rgba(255, 255, 255, 0.7)' : '#64748b',
                          marginTop: '4px',
                          display: 'flex',
                          alignItems: 'center',
                          gap: '6px',
                          justifyContent: isUser ? 'flex-end' : 'flex-start'
                        }}
                      >
                        <span>{msg.timestamp}</span>
                        {msg.aiEngine && <span>• {msg.aiEngine}</span>}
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
                    background: 'rgba(99, 102, 241, 0.25)',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center'
                  }}
                >
                  <Bot size={14} color="#818cf8" />
                </div>
                <div
                  style={{
                    padding: '10px 14px',
                    borderRadius: '16px',
                    background: 'rgba(30, 41, 59, 0.85)',
                    border: '1px solid rgba(255, 255, 255, 0.08)',
                    display: 'flex',
                    gap: '4px',
                    alignItems: 'center'
                  }}
                >
                  <span className="dot-flashing" style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#38bdf8', animation: 'pulse 1s infinite' }} />
                  <span className="dot-flashing" style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#6366f1', animation: 'pulse 1s infinite 0.2s' }} />
                  <span className="dot-flashing" style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#a855f7', animation: 'pulse 1s infinite 0.4s' }} />
                </div>
              </div>
            )}
            <div ref={messagesEndRef} />
          </div>

          {/* Quick Suggestions Chips */}
          {suggestions && suggestions.length > 0 && (
            <div
              style={{
                padding: '8px 16px',
                borderTop: '1px solid rgba(255, 255, 255, 0.05)',
                background: 'rgba(15, 23, 42, 0.6)',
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
                  style={{
                    padding: '5px 12px',
                    borderRadius: '999px',
                    background: 'rgba(56, 189, 248, 0.1)',
                    border: '1px solid rgba(56, 189, 248, 0.25)',
                    color: '#38bdf8',
                    fontSize: '0.73rem',
                    fontWeight: 600,
                    cursor: 'pointer',
                    transition: 'all 0.2s ease',
                    flexShrink: 0
                  }}
                  onMouseEnter={(e) => {
                    e.currentTarget.style.background = 'rgba(56, 189, 248, 0.2)';
                    e.currentTarget.style.transform = 'translateY(-1px)';
                  }}
                  onMouseLeave={(e) => {
                    e.currentTarget.style.background = 'rgba(56, 189, 248, 0.1)';
                    e.currentTarget.style.transform = 'translateY(0)';
                  }}
                >
                  {sug}
                </button>
              ))}
            </div>
          )}

          {/* Input Box */}
          <div
            style={{
              padding: '12px 16px',
              borderTop: '1px solid rgba(255, 255, 255, 0.08)',
              background: 'rgba(30, 41, 59, 0.5)',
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
              style={{
                flex: 1,
                padding: '10px 14px',
                borderRadius: '12px',
                background: 'rgba(15, 23, 42, 0.7)',
                border: '1px solid rgba(255, 255, 255, 0.12)',
                color: '#f8fafc',
                fontSize: '0.85rem',
                outline: 'none'
              }}
              onFocus={(e) => (e.target.style.borderColor = '#38bdf8')}
              onBlur={(e) => (e.target.style.borderColor = 'rgba(255, 255, 255, 0.12)')}
            />
            <button
              onClick={() => handleSend()}
              disabled={!input.trim() || loading}
              style={{
                width: '40px',
                height: '40px',
                borderRadius: '12px',
                background: !input.trim() || loading ? 'rgba(255, 255, 255, 0.1)' : 'linear-gradient(135deg, #0284c7, #6366f1)',
                border: 'none',
                color: '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: !input.trim() || loading ? 'not-allowed' : 'pointer',
                transition: 'all 0.2s',
                boxShadow: !input.trim() || loading ? 'none' : '0 0 15px rgba(56, 189, 248, 0.4)'
              }}
            >
              <Send size={16} />
            </button>
          </div>
        </div>
      )}
    </>
  );
}
