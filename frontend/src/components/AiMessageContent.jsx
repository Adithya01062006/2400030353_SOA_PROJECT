import React, { useState } from 'react';
import { Copy, Check, FileText, CheckCircle2, Clock, AlertCircle, XCircle } from 'lucide-react';

/**
 * Modern, professional AI Message Content Renderer
 * Provides crystal-clear typography, theme-aware contrast,
 * responsive scrollable data tables, and modern badge chips.
 */
export default function AiMessageContent({ content, isDark = false }) {
  if (!content) return null;

  // Clean any character encoding artifacts (e.g. â‚¹ -> ₹)
  const sanitizedContent = content.replace(/â‚¹/g, '₹');

  // Parse markdown content into structured blocks
  const blocks = parseBlocks(sanitizedContent);

  return (
    <div className={`ai-message-body ${isDark ? 'ai-dark' : 'ai-light'}`}>
      {blocks.map((block, idx) => renderBlock(block, idx, isDark))}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Block Parser
// ---------------------------------------------------------------------------
function parseBlocks(rawText) {
  const lines = rawText.split('\n');
  const blocks = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i];

    // 1. Table Detection (Consecutive lines starting with '|')
    if (line.trim().startsWith('|')) {
      const tableLines = [];
      while (i < lines.length && lines[i].trim().startsWith('|')) {
        tableLines.push(lines[i].trim());
        i++;
      }
      blocks.push({ type: 'table', lines: tableLines });
      continue;
    }

    // 2. Headings (###, ##, #)
    if (line.startsWith('#### ')) {
      blocks.push({ type: 'h4', text: line.replace('#### ', '').trim() });
      i++;
      continue;
    }
    if (line.startsWith('### ')) {
      blocks.push({ type: 'h3', text: line.replace('### ', '').trim() });
      i++;
      continue;
    }
    if (line.startsWith('## ')) {
      blocks.push({ type: 'h2', text: line.replace('## ', '').trim() });
      i++;
      continue;
    }

    // 3. Blockquote (> ...)
    if (line.startsWith('> ')) {
      blocks.push({ type: 'quote', text: line.replace('> ', '').trim() });
      i++;
      continue;
    }

    // 4. Bullet list items (- or *)
    if (line.startsWith('- ') || line.startsWith('* ')) {
      blocks.push({ type: 'bullet', text: line.replace(/^[-*]\s+/, '').trim() });
      i++;
      continue;
    }

    // 5. Numbered list items (1., 2., etc.)
    const numberedMatch = line.match(/^(\d+)\.\s+(.*)/);
    if (numberedMatch) {
      blocks.push({ type: 'numbered', num: numberedMatch[1], text: numberedMatch[2].trim() });
      i++;
      continue;
    }

    // 6. Spacer / Empty line
    if (line.trim() === '') {
      blocks.push({ type: 'spacer' });
      i++;
      continue;
    }

    // 7. Regular paragraph text
    blocks.push({ type: 'paragraph', text: line.trim() });
    i++;
  }

  return blocks;
}

// ---------------------------------------------------------------------------
// Block Renderer
// ---------------------------------------------------------------------------
function renderBlock(block, key, isDark) {
  switch (block.type) {
    case 'h2':
      return (
        <h3
          key={key}
          style={{
            fontSize: '1.15rem',
            fontWeight: 800,
            color: isDark ? '#38bdf8' : '#0369a1',
            marginTop: '12px',
            marginBottom: '6px',
            letterSpacing: '-0.01em',
            display: 'flex',
            alignItems: 'center',
            gap: '6px'
          }}
        >
          {parseInline(block.text, isDark)}
        </h3>
      );

    case 'h3':
      return (
        <h4
          key={key}
          style={{
            fontSize: '0.98rem',
            fontWeight: 800,
            color: isDark ? '#67e8f9' : '#0284c7',
            marginTop: '10px',
            marginBottom: '4px',
            letterSpacing: '-0.01em'
          }}
        >
          {parseInline(block.text, isDark)}
        </h4>
      );

    case 'h4':
      return (
        <h5
          key={key}
          style={{
            fontSize: '0.88rem',
            fontWeight: 700,
            color: isDark ? '#94a3b8' : '#475569',
            marginTop: '8px',
            marginBottom: '4px',
            textTransform: 'uppercase',
            letterSpacing: '0.04em'
          }}
        >
          {parseInline(block.text, isDark)}
        </h5>
      );

    case 'quote':
      return (
        <div
          key={key}
          style={{
            margin: '8px 0',
            padding: '8px 14px',
            borderLeft: `3px solid ${isDark ? '#38bdf8' : '#0284c7'}`,
            background: isDark ? 'rgba(56, 189, 248, 0.08)' : 'rgba(2, 132, 199, 0.06)',
            borderRadius: '0 8px 8px 0',
            fontStyle: 'italic',
            fontSize: '0.84rem',
            color: isDark ? '#cbd5e1' : '#334155'
          }}
        >
          {parseInline(block.text, isDark)}
        </div>
      );

    case 'bullet':
      return (
        <div
          key={key}
          style={{
            display: 'flex',
            alignItems: 'flex-start',
            gap: '8px',
            margin: '4px 0',
            fontSize: '0.86rem',
            lineHeight: 1.55,
            color: isDark ? '#e2e8f0' : '#1e293b'
          }}
        >
          <span
            style={{
              color: isDark ? '#38bdf8' : '#0284c7',
              fontSize: '1rem',
              lineHeight: 1,
              marginTop: '2px',
              flexShrink: 0
            }}
          >
            •
          </span>
          <div style={{ flex: 1 }}>{parseInline(block.text, isDark)}</div>
        </div>
      );

    case 'numbered':
      return (
        <div
          key={key}
          style={{
            display: 'flex',
            alignItems: 'flex-start',
            gap: '8px',
            margin: '5px 0',
            fontSize: '0.86rem',
            lineHeight: 1.55,
            color: isDark ? '#e2e8f0' : '#1e293b'
          }}
        >
          <span
            style={{
              width: '18px',
              height: '18px',
              borderRadius: '50%',
              background: isDark ? 'rgba(56, 189, 248, 0.2)' : 'rgba(2, 132, 199, 0.12)',
              color: isDark ? '#38bdf8' : '#0284c7',
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontSize: '0.72rem',
              fontWeight: 800,
              marginTop: '2px',
              flexShrink: 0
            }}
          >
            {block.num}
          </span>
          <div style={{ flex: 1 }}>{parseInline(block.text, isDark)}</div>
        </div>
      );

    case 'table':
      return renderTableBlock(block.lines, key, isDark);

    case 'spacer':
      return <div key={key} style={{ height: '6px' }} />;

    case 'paragraph':
    default:
      return (
        <p
          key={key}
          style={{
            margin: '4px 0',
            fontSize: '0.86rem',
            lineHeight: 1.6,
            color: isDark ? '#e2e8f0' : '#1e293b'
          }}
        >
          {parseInline(block.text, isDark)}
        </p>
      );
  }
}

// ---------------------------------------------------------------------------
// Table Renderer
// ---------------------------------------------------------------------------
function renderTableBlock(lines, key, isDark) {
  if (!lines || lines.length === 0) return null;

  // Split lines into cells
  const parsedRows = lines.map((l) =>
    l
      .split('|')
      .map((c) => c.trim())
      .filter((c) => c.length > 0)
  );

  // Filter out markdown divider rows (| :--- | :--- |)
  const validRows = parsedRows.filter(
    (row) => !row.some((cell) => cell.includes('---'))
  );

  if (validRows.length === 0) return null;

  const headerRow = validRows[0];
  const dataRows = validRows.slice(1);

  return (
    <div
      key={key}
      className="ai-table-scroll-wrapper"
      style={{
        margin: '10px 0',
        borderRadius: '10px',
        border: isDark ? '1px solid rgba(255, 255, 255, 0.1)' : '1px solid #cbd5e1',
        overflow: 'hidden',
        background: isDark ? 'rgba(15, 23, 42, 0.6)' : '#ffffff',
        boxShadow: isDark
          ? '0 4px 12px rgba(0, 0, 0, 0.25)'
          : '0 2px 8px -2px rgba(15, 23, 42, 0.08)'
      }}
    >
      <div style={{ overflowX: 'auto', width: '100%' }}>
        <table
          style={{
            width: '100%',
            minWidth: '320px',
            borderCollapse: 'collapse',
            fontSize: '0.8rem',
            textAlign: 'left'
          }}
        >
          <thead>
            <tr
              style={{
                background: isDark ? 'rgba(30, 41, 59, 0.9)' : '#f1f5f9',
                borderBottom: isDark ? '1px solid rgba(255, 255, 255, 0.12)' : '1px solid #cbd5e1'
              }}
            >
              {headerRow.map((head, hIdx) => (
                <th
                  key={hIdx}
                  style={{
                    padding: '8px 12px',
                    fontWeight: 800,
                    fontSize: '0.74rem',
                    textTransform: 'uppercase',
                    letterSpacing: '0.04em',
                    color: isDark ? '#94a3b8' : '#475569',
                    whiteSpace: 'nowrap'
                  }}
                >
                  {parseInline(head, isDark)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {dataRows.map((row, rIdx) => (
              <tr
                key={rIdx}
                style={{
                  borderBottom:
                    rIdx < dataRows.length - 1
                      ? isDark
                        ? '1px solid rgba(255, 255, 255, 0.05)'
                        : '1px solid #e2e8f0'
                      : 'none',
                  background:
                    rIdx % 2 === 1
                      ? isDark
                        ? 'rgba(255, 255, 255, 0.02)'
                        : '#f8fafc'
                      : 'transparent'
                }}
              >
                {row.map((cell, cIdx) => (
                  <td
                    key={cIdx}
                    style={{
                      padding: '8px 12px',
                      verticalAlign: 'middle',
                      color: isDark ? '#e2e8f0' : '#1e293b'
                    }}
                  >
                    {renderCellContent(cell, isDark)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Specialized Table Cell Renderer
// ---------------------------------------------------------------------------
function renderCellContent(cellText, isDark) {
  const clean = cellText.replace(/`/g, '').trim();

  // 1. Status Badges: ACTIVE, SUCCESS
  if (/^(SUCCESS|ACTIVE|GOOD)$/i.test(clean)) {
    return (
      <span
        style={{
          display: 'inline-flex',
          alignItems: 'center',
          gap: '4px',
          padding: '2px 8px',
          borderRadius: '999px',
          background: isDark ? 'rgba(16, 185, 129, 0.2)' : '#dcfce7',
          color: isDark ? '#34d399' : '#15803d',
          fontWeight: 700,
          fontSize: '0.72rem'
        }}
      >
        <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#10b981' }} />
        {clean.toUpperCase()}
      </span>
    );
  }

  // 2. Status Badges: EXPIRED, FAILED
  if (/^(EXPIRED|FAILED)$/i.test(clean)) {
    return (
      <span
        style={{
          display: 'inline-flex',
          alignItems: 'center',
          gap: '4px',
          padding: '2px 8px',
          borderRadius: '999px',
          background: isDark ? 'rgba(239, 68, 68, 0.2)' : '#fee2e2',
          color: isDark ? '#f87171' : '#b91c1c',
          fontWeight: 700,
          fontSize: '0.72rem'
        }}
      >
        <span style={{ width: '6px', height: '6px', borderRadius: '50%', background: '#ef4444' }} />
        {clean.toUpperCase()}
      </span>
    );
  }

  // 3. Status Badges: CANCELLED
  if (/^CANCELLED$/i.test(clean)) {
    return (
      <span
        style={{
          display: 'inline-flex',
          alignItems: 'center',
          gap: '4px',
          padding: '2px 8px',
          borderRadius: '999px',
          background: isDark ? 'rgba(148, 163, 184, 0.2)' : '#f1f5f9',
          color: isDark ? '#94a3b8' : '#475569',
          fontWeight: 600,
          fontSize: '0.72rem'
        }}
      >
        {clean.toUpperCase()}
      </span>
    );
  }

  // 4. Invoice ID Badge (INV-xxx)
  if (/^INV-\d+/i.test(clean)) {
    return (
      <span
        style={{
          display: 'inline-flex',
          alignItems: 'center',
          gap: '4px',
          padding: '2px 8px',
          borderRadius: '6px',
          background: isDark ? 'rgba(56, 189, 248, 0.15)' : '#e0f2fe',
          color: isDark ? '#38bdf8' : '#0369a1',
          fontWeight: 800,
          fontSize: '0.78rem',
          fontFamily: 'monospace'
        }}
      >
        🧾 {clean}
      </span>
    );
  }

  // 5. Transaction Reference Badge (TXN-xxx) - NEVER vertically wrapped
  if (/^TXN-/i.test(clean)) {
    return (
      <span
        style={{
          display: 'inline-block',
          padding: '3px 8px',
          borderRadius: '6px',
          background: isDark ? 'rgba(255, 255, 255, 0.06)' : '#f1f5f9',
          color: isDark ? '#cbd5e1' : '#334155',
          border: isDark ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid #cbd5e1',
          fontSize: '0.74rem',
          fontFamily: 'monospace',
          whiteSpace: 'nowrap'
        }}
        title={clean}
      >
        {clean}
      </span>
    );
  }

  // 6. User ID badge (#1, #2...)
  if (/^#\d+/.test(clean)) {
    return (
      <span
        style={{
          padding: '2px 6px',
          borderRadius: '4px',
          background: isDark ? 'rgba(99, 102, 241, 0.15)' : '#e0e7ff',
          color: isDark ? '#a5b4fc' : '#4338ca',
          fontWeight: 700,
          fontSize: '0.75rem',
          fontFamily: 'monospace'
        }}
      >
        {clean}
      </span>
    );
  }

  // Fallback to inline formatting
  return parseInline(cellText, isDark);
}

// ---------------------------------------------------------------------------
// Inline Formatter (**bold**, *italic*, `code`)
// ---------------------------------------------------------------------------
function parseInline(str, isDark) {
  if (!str) return null;

  // Split on **bold**, *italic*, and `code`
  const regex = /(\*\*.*?\*\*|\*[^*\n]+\*|`[^`\n]+`)/g;
  const parts = str.split(regex);

  return parts.map((part, i) => {
    if (!part) return null;

    // Bold (**text**)
    if (part.startsWith('**') && part.endsWith('**') && part.length >= 4) {
      const inner = part.slice(2, -2);
      return (
        <strong
          key={i}
          style={{
            fontWeight: 800,
            color: isDark ? '#ffffff' : '#0f172a'
          }}
        >
          {inner}
        </strong>
      );
    }

    // Italic (*text*)
    if (part.startsWith('*') && part.endsWith('*') && part.length >= 2 && !part.startsWith('**')) {
      const inner = part.slice(1, -1);
      return (
        <em
          key={i}
          style={{
            fontStyle: 'italic',
            color: isDark ? '#cbd5e1' : '#475569'
          }}
        >
          {inner}
        </em>
      );
    }

    // Code (`code`)
    if (part.startsWith('`') && part.endsWith('`') && part.length >= 2) {
      const inner = part.slice(1, -1);
      return (
        <code
          key={i}
          style={{
            background: isDark ? 'rgba(56, 189, 248, 0.15)' : '#e0f2fe',
            color: isDark ? '#38bdf8' : '#0284c7',
            padding: '1px 6px',
            borderRadius: '4px',
            fontSize: '0.84em',
            fontFamily: 'monospace',
            fontWeight: 700,
            border: isDark ? '1px solid rgba(56, 189, 248, 0.25)' : '1px solid #bae6fd'
          }}
        >
          {inner}
        </code>
      );
    }

    return part;
  });
}
