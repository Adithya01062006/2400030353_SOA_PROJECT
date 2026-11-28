import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { sendAiMessage, getAiStatus } from '../api/ai';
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
  ExternalLink
} from 'lucide-react';
import { Link } from 'react-router-dom';

export default function AssistantPage() {
  const { user } = useAuth();
  const isAdmin = user && user.role === 'ADMIN';

  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [aiStatus, setAiStatus] = useState(null);
  const [suggestions, setSuggestions] = useState([]);
  const messagesEndRef = useRef(null);

  useEffect(() => {
    if (user) {
      const initialSuggestions = isAdmin
        ? [
            'How many users are registered?',
            'Show platform revenue report',
            'Subscription statistics breakdown',
            'Available catalog plans',
            'Recent system broadcasts'
          ]
        : [
            'What are my active subscriptions?',
            'When is my next renewal date?',
            'Show my payment invoices',
            'What subscription plans are available?',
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

  // Simple Markdown-like formatter for clean typography
  const renderFormattedText = (content) => {
    if (!content) return null;
    const lines = content.split('\n');
    return lines.map((line, idx) => {
      if (line.startsWith('### ')) {
        return (
          <h4 key={idx} style={{ fontSize: '1rem', fontWeight: 800, color: '#38bdf8', marginTop: '10px', marginBottom: '4px' }}>
            {line.replace('### ', '')}
          </h4>
        );
      }
      if (line.startsWith('## ')) {
        return (
          <h3 key={idx} style={{ fontSize: '1.15rem', fontWeight: 800, color: '#f8fafc', marginTop: '12px', marginBottom: '6px' }}>
            {line.replace('## ', '')}
          </h3>
        );
      }
      if (line.startsWith('- ')) {
        const text = line.replace('- ', '');
        return (
          <div key={idx} style={{ display: 'flex', gap: '8px', alignItems: 'flex-start', margin: '4px 0' }}>
            <span style={{ color: '#38bdf8', fontWeight: 800 }}>•</span>
            <span style={{ color: '#e2e8f0' }}>{parseInlineStyles(text)}</span>
          </div>
        );
      }
      if (line.startsWith('|')) {
        if (line.includes('---')) return null;
        const cells = line.split('|').map((c) => c.trim()).filter((c) => c.length > 0);
        return (
          <div key={idx} style={{ display: 'grid', gridTemplateColumns: `repeat(${cells.length}, 1fr)`, gap: '12px', padding: '6px 0', borderBottom: '1px solid rgba(255,255,255,0.06)', fontSize: '0.85rem' }}>
            {cells.map((cell, cIdx) => (
              <span key={cIdx}>{parseInlineStyles(cell)}</span>
            ))}
          </div>
        );
      }
      if (line.trim() === '') {
        return <div key={idx} style={{ height: '8px' }} />;
      }
      return <p key={idx} style={{ margin: '3px 0', color: '#e2e8f0' }}>{parseInlineStyles(line)}</p>;
    });
  };

  const parseInlineStyles = (str) => {
    const parts = str.split(/(\*\*.*?\*\*|`.*?`)/g);
    return parts.map((part, i) => {
      if (part.startsWith('**') && part.endsWith('**')) {
        return <strong key={i} style={{ color: '#f8fafc', fontWeight: 700 }}>{part.slice(2, -2)}</strong>;
      }
      if (part.startsWith('`') && part.endsWith('`')) {
        return (
          <code key={i} style={{ background: 'rgba(56, 189, 248, 0.15)', color: '#38bdf8', padding: '1px 6px', borderRadius: '4px', fontSize: '0.85em' }}>
            {part.slice(1, -1)}
          </code>
        );
      }
      return part;
    });
  };

  return (
    <div className="container" style={{ paddingTop: '32px', paddingBottom: '60px', minHeight: 'calc(100vh - 80px)' }}>
      {/* Top Banner */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '16px', marginBottom: '28px' }}>
        <div>
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', padding: '4px 14px', borderRadius: '999px', background: 'rgba(56, 189, 248, 0.12)', border: '1px solid rgba(56, 189, 248, 0.3)', color: '#38bdf8', fontSize: '0.75rem', fontWeight: 700, marginBottom: '8px' }}>
            <Sparkles size={14} /> AI SUBSCRIPTION COPILOT
          </div>
          <h1 style={{ fontSize: '2.2rem', fontWeight: 900, color: 'var(--text-primary)', margin: 0, letterSpacing: '-0.02em' }}>
            SubTrack <span className="gradient-text">AI Assistant</span>
          </h1>
          <p style={{ color: '#94a3b8', fontSize: '0.95rem', marginTop: '6px' }}>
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
                <div style={{ fontWeight: 800, fontSize: '0.9rem', color: '#f8fafc' }}>AI Engine Status</div>
                <div style={{ fontSize: '0.72rem', color: '#10b981', display: 'flex', alignItems: 'center', gap: '4px', fontWeight: 600 }}>
                  <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#10b981', display: 'inline-block' }} />
                  Operational (Zero Downtime)
                </div>
              </div>
            </div>

            <div style={{ background: 'rgba(0, 0, 0, 0.25)', borderRadius: '12px', padding: '12px', fontSize: '0.78rem', display: 'flex', flexDirection: 'column', gap: '8px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: '#94a3b8' }}>Primary Model:</span>
                <span style={{ color: '#38bdf8', fontWeight: 700 }}>{aiStatus?.ollamaModel || 'llama3 (Ollama)'}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: '#94a3b8' }}>Local Ollama:</span>
                <span style={{ color: aiStatus?.ollamaOnline ? '#10b981' : '#f59e0b', fontWeight: 700 }}>
                  {aiStatus?.ollamaOnline ? 'Connected' : 'Offline (Fallback Active)'}
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: '#94a3b8' }}>Fallback Engine:</span>
                <span style={{ color: '#a855f7', fontWeight: 700 }}>Smart Microservices NLP</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span style={{ color: '#94a3b8' }}>Data Source:</span>
                <span style={{ color: '#f8fafc', fontWeight: 600 }}>Live Spring Cloud DB</span>
              </div>
            </div>
          </div>

          {/* User Context & Role Card */}
          <div className="card-glass" style={{ padding: '20px' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px', marginBottom: '14px' }}>
              <div style={{ width: '36px', height: '36px', borderRadius: '10px', background: isAdmin ? 'rgba(239, 68, 68, 0.2)' : 'rgba(56, 189, 248, 0.2)', border: isAdmin ? '1px solid rgba(239, 68, 68, 0.4)' : '1px solid rgba(56, 189, 248, 0.4)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                {isAdmin ? <Shield size={18} color="#f87171" /> : <User size={18} color="#38bdf8" />}
              </div>
              <div>
                <div style={{ fontWeight: 800, fontSize: '0.9rem', color: '#f8fafc' }}>{user.name}</div>
                <div style={{ fontSize: '0.72rem', color: '#94a3b8' }}>{user.email}</div>
              </div>
            </div>

            <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', padding: '4px 10px', borderRadius: '6px', background: isAdmin ? 'rgba(239, 68, 68, 0.15)' : 'rgba(56, 189, 248, 0.15)', color: isAdmin ? '#f87171' : '#38bdf8', fontSize: '0.75rem', fontWeight: 700 }}>
              <span>ROLE: {user.role}</span>
            </div>

            <p style={{ fontSize: '0.78rem', color: '#94a3b8', marginTop: '12px', lineHeight: 1.5 }}>
              {isAdmin
                ? 'Authorized for platform-wide audits, user listings, and revenue metrics.'
                : 'Personal privacy scope active. You can safely inspect all your private subscriptions and billing records.'}
            </p>
          </div>

          {/* Quick Topic Prompts */}
          <div className="card-glass" style={{ padding: '20px' }}>
            <div style={{ fontSize: '0.82rem', fontWeight: 800, color: '#f8fafc', textTransform: 'uppercase', letterSpacing: '0.05em', marginBottom: '12px' }}>
              Suggested Inquiries
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
              {(isAdmin
                ? [
                    { icon: Users, label: 'How many users are registered?' },
                    { icon: BarChart3, label: 'Show platform revenue report' },
                    { icon: CheckCircle2, label: 'Subscription statistics breakdown' },
                    { icon: Package, label: 'Available catalog plans' }
                  ]
                : [
                    { icon: Clock, label: 'When is my next renewal date?' },
                    { icon: CheckCircle2, label: 'What are my active subscriptions?' },
                    { icon: CreditCard, label: 'Show my payment invoices' },
                    { icon: Package, label: 'What plans are available?' },
                    { icon: HelpCircle, label: 'How do I cancel or renew?' }
                  ]
              ).map((topic, tIdx) => {
                const IconComponent = topic.icon;
                return (
                  <button
                    key={tIdx}
                    onClick={() => handleSend(topic.label)}
                    disabled={loading}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: '10px',
                      padding: '10px 14px',
                      borderRadius: '12px',
                      background: 'rgba(255, 255, 255, 0.03)',
                      border: '1px solid rgba(255, 255, 255, 0.06)',
                      color: '#cbd5e1',
                      fontSize: '0.82rem',
                      fontWeight: 600,
                      textAlign: 'left',
                      cursor: 'pointer',
                      transition: 'all 0.2s ease'
                    }}
                    onMouseEnter={(e) => {
                      e.currentTarget.style.background = 'rgba(56, 189, 248, 0.12)';
                      e.currentTarget.style.borderColor = 'rgba(56, 189, 248, 0.3)';
                      e.currentTarget.style.color = '#38bdf8';
                    }}
                    onMouseLeave={(e) => {
                      e.currentTarget.style.background = 'rgba(255, 255, 255, 0.03)';
                      e.currentTarget.style.borderColor = 'rgba(255, 255, 255, 0.06)';
                      e.currentTarget.style.color = '#cbd5e1';
                    }}
                  >
                    <IconComponent size={15} style={{ color: '#38bdf8', flexShrink: 0 }} />
                    <span>{topic.label}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        {/* Right Column: Interactive Chat Console */}
        <div
          className="card-glass"
          style={{
            height: '720px',
            display: 'flex',
            flexDirection: 'column',
            overflow: 'hidden',
            padding: 0
          }}
        >
          {/* Chat Header */}
          <div
            style={{
              padding: '16px 24px',
              borderBottom: '1px solid rgba(255, 255, 255, 0.08)',
              background: 'linear-gradient(180deg, rgba(30, 41, 59, 0.6) 0%, rgba(15, 23, 42, 0.4) 100%)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between'
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <div style={{ width: '40px', height: '40px', borderRadius: '12px', background: 'linear-gradient(135deg, #0284c7, #6366f1)', display: 'flex', alignItems: 'center', justifyContent: 'center', boxShadow: '0 0 20px rgba(56, 189, 248, 0.4)' }}>
                <Bot size={22} color="#ffffff" />
              </div>
              <div>
                <div style={{ fontWeight: 800, fontSize: '1.05rem', color: '#f8fafc' }}>
                  SubTrack Intelligence Console
                </div>
                <div style={{ fontSize: '0.75rem', color: '#94a3b8' }}>
                  Powered by local AI models & Spring Cloud microservices
                </div>
              </div>
            </div>

            <div style={{ display: 'flex', gap: '12px' }}>
              <Link to="/subscriptions" className="btn btn-outline-blue" style={{ padding: '6px 14px', fontSize: '0.78rem' }}>
                My Subscriptions <ExternalLink size={12} />
              </Link>
              <Link to="/plans" className="btn btn-electric" style={{ padding: '6px 14px', fontSize: '0.78rem' }}>
                Browse Plans <ExternalLink size={12} />
              </Link>
            </div>
          </div>

          {/* Messages Scroll Area */}
          <div
            style={{
              flex: 1,
              padding: '24px',
              overflowY: 'auto',
              display: 'flex',
              flexDirection: 'column',
              gap: '16px'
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
                      maxWidth: '82%'
                    }}
                  >
                    <div
                      style={{
                        width: '34px',
                        height: '34px',
                        borderRadius: '10px',
                        background: isUser ? 'rgba(56, 189, 248, 0.2)' : 'rgba(99, 102, 241, 0.25)',
                        border: isUser ? '1px solid rgba(56, 189, 248, 0.4)' : '1px solid rgba(99, 102, 241, 0.4)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        flexShrink: 0
                      }}
                    >
                      {isUser ? <User size={16} color="#38bdf8" /> : <Bot size={16} color="#818cf8" />}
                    </div>

                    <div
                      style={{
                        padding: '16px 18px',
                        borderRadius: isUser ? '20px 4px 20px 20px' : '4px 20px 20px 20px',
                        background: isUser
                          ? 'linear-gradient(135deg, #0284c7, #2563eb)'
                          : 'rgba(30, 41, 59, 0.9)',
                        border: isUser ? 'none' : '1px solid rgba(255, 255, 255, 0.08)',
                        color: '#f8fafc',
                        fontSize: '0.92rem',
                        lineHeight: 1.6,
                        boxShadow: isUser ? '0 8px 24px rgba(2, 132, 199, 0.35)' : '0 4px 20px rgba(0, 0, 0, 0.3)',
                        wordBreak: 'break-word'
                      }}
                    >
                      {isUser ? msg.text : renderFormattedText(msg.text)}

                      <div
                        style={{
                          fontSize: '0.7rem',
                          color: isUser ? 'rgba(255, 255, 255, 0.7)' : '#64748b',
                          marginTop: '8px',
                          display: 'flex',
                          alignItems: 'center',
                          gap: '8px',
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
              <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                <div style={{ width: '34px', height: '34px', borderRadius: '10px', background: 'rgba(99, 102, 241, 0.25)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                  <Bot size={16} color="#818cf8" />
                </div>
                <div style={{ padding: '14px 20px', borderRadius: '20px', background: 'rgba(30, 41, 59, 0.9)', border: '1px solid rgba(255, 255, 255, 0.08)', display: 'flex', gap: '6px', alignItems: 'center' }}>
                  <span style={{ fontSize: '0.85rem', color: '#94a3b8', marginRight: '6px' }}>SubTrack AI is thinking</span>
                  <span style={{ width: '8px', height: '8px', borderRadius: '50%', background: '#38bdf8', animation: 'pulse 1s infinite' }} />
                  <span style={{ width: '8px', height: '8px', borderRadius: '50%', background: '#6366f1', animation: 'pulse 1s infinite 0.2s' }} />
                  <span style={{ width: '8px', height: '8px', borderRadius: '50%', background: '#a855f7', animation: 'pulse 1s infinite 0.4s' }} />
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
                borderTop: '1px solid rgba(255, 255, 255, 0.05)',
                background: 'rgba(15, 23, 42, 0.7)',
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
                  style={{
                    padding: '6px 14px',
                    borderRadius: '999px',
                    background: 'rgba(56, 189, 248, 0.1)',
                    border: '1px solid rgba(56, 189, 248, 0.25)',
                    color: '#38bdf8',
                    fontSize: '0.78rem',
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

          {/* Chat Input Bar */}
          <div
            style={{
              padding: '16px 20px',
              borderTop: '1px solid rgba(255, 255, 255, 0.08)',
              background: 'rgba(30, 41, 59, 0.6)',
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
              style={{
                flex: 1,
                padding: '12px 18px',
                borderRadius: '14px',
                background: 'rgba(15, 23, 42, 0.8)',
                border: '1px solid rgba(255, 255, 255, 0.12)',
                color: '#f8fafc',
                fontSize: '0.9rem',
                outline: 'none'
              }}
              onFocus={(e) => (e.target.style.borderColor = '#38bdf8')}
              onBlur={(e) => (e.target.style.borderColor = 'rgba(255, 255, 255, 0.12)')}
            />
            <button
              onClick={() => handleSend()}
              disabled={!input.trim() || loading}
              className="btn btn-electric"
              style={{
                padding: '12px 24px',
                display: 'flex',
                alignItems: 'center',
                gap: '8px',
                fontSize: '0.9rem'
              }}
            >
              <span>Send</span>
              <Send size={15} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
