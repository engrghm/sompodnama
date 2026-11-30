import React, { useState, useRef, useEffect, Component } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import {
  Send,
  Bot,
  User,
  Loader2,
  BrainCircuit,
  ChevronDown,
  ChevronRight,
  X,
  Database,
} from 'lucide-react';
import { useDashboard } from '../context/DashboardContext';

// Required component to catch ReactMarkdown v10+ crash parsing errors
class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, error: null };
  }
  static getDerivedStateFromError(error) {
    return { hasError: true, error };
  }
  render() {
    if (this.state.hasError) {
      return (
        <div className="text-rose-500 text-xs p-2">
          Markdown Render Error: {this.state.error?.message}
        </div>
      );
    }
    return this.props.children;
  }
}

const STARTER_SUGGESTIONS = [
  'Summarize my total portfolio worth and top performing assets',
  'Analyze my monthly income vs expense cashflow',
  'Which receivables or pending items need follow-up?',
];

export default function ChatPanel({ isOpen, onClose, contextText, pendingPrompt, onConsumePrompt, backendStatus }) {
  const { dataset, kpis } = useDashboard();
  const [messages, setMessages] = useState([
    {
      role: 'model',
      content:
        'Hi! Ask me anything about your **Takar Khata** portfolio, monthly cashflow (`আয়-ব্যয়`), receivables (`পাওনা-দেনা`), or BigQuery analytics.',
      suggestions: STARTER_SUGGESTIONS,
    },
  ]);
  const [input, setInput] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [expandedThoughts, setExpandedThoughts] = useState({});
  const bottomRef = useRef(null);
  const textareaRef = useRef(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isLoading]);

  useEffect(() => {
    if (textareaRef.current) {
      textareaRef.current.style.height = 'auto';
      const scrollHeight = textareaRef.current.scrollHeight;
      textareaRef.current.style.height = Math.min(scrollHeight, 112) + 'px';
      textareaRef.current.style.overflowY = scrollHeight > 112 ? 'auto' : 'hidden';
    }
  }, [input]);

  useEffect(() => {
    if (isOpen && pendingPrompt) {
      handleSend(null, pendingPrompt);
      onConsumePrompt?.();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, pendingPrompt]);

  const toggleThought = (idx) => {
    setExpandedThoughts((prev) => ({ ...prev, [idx]: !prev[idx] }));
  };

  const handleKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSend(e);
    }
  };

  const handleSend = async (e, overrideText = null) => {
    e?.preventDefault();
    const textToSend = overrideText || input;
    if (!textToSend.trim() || isLoading) return;

    if (!overrideText) setInput('');
    setIsLoading(true);

    const currentMessages = [...messages, { role: 'user', content: textToSend.trim() }];
    const nextIdx = currentMessages.length;
    let thinking = '';
    let reply = '';
    const suggestions = [];

    setMessages([
      ...currentMessages,
      { role: 'model', content: '', thoughts: '', suggestions: [] },
    ]);

    try {
      const response = await fetch('/api/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message: contextText
            ? `[Context: ${contextText}] ${textToSend.trim()}`
            : textToSend.trim(),
          history: currentMessages.slice(0, -1).map((m) => ({
            role: m.role,
            content: m.content,
          })),
          snapshot: {
            kpis,
            records: dataset.records,
            monthlyCashflow: dataset.monthlyCashflow,
          },
        }),
      });

      if (!response.ok || !response.body) {
        throw new Error(`HTTP ${response.status} from chat API`);
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (true) {
        const { value, done } = await reader.read();
        if (done) break;

        setIsLoading(false);
        buffer += decoder.decode(value, { stream: true });

        const lines = buffer.split('\n');
        buffer = lines.pop() ?? '';

        for (const line of lines) {
          if (line.startsWith('data: ')) {
            const dataStr = line.replace('data: ', '').trim();
            if (dataStr === '[DONE]') break;
            if (dataStr) {
              try {
                const parsed = JSON.parse(dataStr);
                if (parsed.type === 'THOUGHT') {
                  thinking += parsed.content + '\n';
                } else if (parsed.type === 'SUGGESTION') {
                  if (!suggestions.includes(parsed.content)) {
                    suggestions.push(parsed.content);
                  }
                } else {
                  reply += parsed.content;
                }

                setMessages((prev) => {
                  const updated = [...prev];
                  updated[nextIdx] = {
                    role: 'model',
                    content: reply,
                    thoughts: thinking,
                    suggestions: [...suggestions],
                  };
                  return updated;
                });
              } catch (parseErr) {
                console.error('SSE JSON parse fail:', dataStr, parseErr);
              }
            }
          }
        }
      }
    } catch (error) {
      console.error('Chat SSE Error:', error);
      setMessages([
        ...currentMessages,
        {
          role: 'model',
          content: `**Connection Error:** Unable to reach \`/api/chat\` (${error.message}). Make sure the Express backend server is running on port 3001.`,
        },
      ]);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <aside
      aria-label="Gemini Data Analytics Chat"
      className={`fixed top-0 right-0 z-40 h-full w-full sm:w-[420px] bg-white dark:bg-[#0c0c0f] border-l border-zinc-200 dark:border-zinc-800 shadow-2xl flex flex-col transition-transform duration-300 ${
        isOpen ? 'translate-x-0' : 'translate-x-full pointer-events-none'
      }`}
    >
      {/* Header */}
      <div className="flex items-center justify-between p-4 border-b border-zinc-200 dark:border-zinc-800">
        <div className="flex items-center gap-2.5 min-w-0">
          <div className="w-8 h-8 rounded-lg bg-blue-600/10 dark:bg-blue-500/20 text-blue-600 dark:text-blue-400 flex items-center justify-center flex-shrink-0">
            <Bot className="w-4 h-4" />
          </div>
          <div className="min-w-0">
            <div className="font-semibold text-sm text-zinc-950 dark:text-zinc-50 truncate">
              Gemini Data Analyst
            </div>
            <div className="flex items-center gap-1 text-[11px] text-zinc-500 dark:text-zinc-400">
              <Database className="w-3 h-3" />
              <span>
                {backendStatus?.mode === 'bigquery'
                  ? 'BigQuery Connected'
                  : 'Local Takar Khata Analytics'}
              </span>
            </div>
          </div>
        </div>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close chat panel"
          className="p-1.5 rounded-lg text-zinc-500 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-zinc-800 transition-colors cursor-pointer"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      {/* Context Chip */}
      {contextText && (
        <div className="px-4 py-2 bg-blue-50 dark:bg-blue-950/30 border-b border-blue-200 dark:border-blue-900/40 text-xs text-blue-700 dark:text-blue-300 truncate">
          Focus: {contextText}
        </div>
      )}

      {/* Message Stream */}
      <div className="flex-1 overflow-y-auto p-4 flex flex-col gap-4">
        {messages.map((m, i) => (
          <div key={i} className={`flex gap-3 ${m.role === 'user' ? 'flex-row-reverse' : 'flex-row'}`}>
            <div className="flex-shrink-0 w-8 h-8 rounded-full bg-zinc-200 dark:bg-zinc-800 flex items-center justify-center">
              {m.role === 'user' ? (
                <User className="w-4 h-4 text-zinc-700 dark:text-zinc-300" />
              ) : (
                <Bot className="w-4 h-4 text-blue-600 dark:text-blue-400" />
              )}
            </div>
            <div className="max-w-[85%] flex flex-col gap-2 min-w-0">
              {/* 1. Thoughts Box (Collapsible) */}
              {m.role === 'model' && m.thoughts && m.thoughts.trim().length > 0 && (
                <div className="bg-zinc-50 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-800 rounded-xl overflow-hidden shadow-sm">
                  <button
                    type="button"
                    onClick={() => toggleThought(i)}
                    className="w-full flex items-center gap-2 px-3 py-2 text-xs font-medium text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-zinc-800/60 transition-colors cursor-pointer"
                  >
                    {expandedThoughts[i] ? (
                      <ChevronDown className="w-3.5 h-3.5 flex-shrink-0" />
                    ) : (
                      <ChevronRight className="w-3.5 h-3.5 flex-shrink-0" />
                    )}
                    <BrainCircuit className="w-3.5 h-3.5 text-blue-500 flex-shrink-0" />
                    <span className="truncate text-left">
                      {(() => {
                        if (m.content && m.content.length > 0) return 'View reasoning process';
                        const lines = m.thoughts.split('\n').filter((l) => l.trim().length > 0);
                        return lines.length > 0 ? lines[lines.length - 1] : 'Analyzing context...';
                      })()}
                    </span>
                  </button>
                  {expandedThoughts[i] && (
                    <div className="px-3 pb-3 pt-2.5 border-t border-zinc-200 dark:border-zinc-800 max-h-[220px] overflow-y-auto bg-zinc-100 dark:bg-black/30 text-[11px] font-mono leading-relaxed text-zinc-600 dark:text-zinc-400 flex flex-col gap-1.5">
                      {m.thoughts
                        .split('\n')
                        .filter((l) => l.trim().length > 0)
                        .map((line, idx) => (
                          <div key={idx} className="flex gap-2 items-start">
                            <span className="text-zinc-400 dark:text-zinc-600 mt-[1px]">›</span>
                            <span className="break-words whitespace-pre-wrap">{line}</span>
                          </div>
                        ))}
                    </div>
                  )}
                </div>
              )}

              {/* 2. Loading Pulse */}
              {m.role === 'model' && !m.content && !expandedThoughts[i] && (
                <div className="flex items-center gap-2 text-xs text-zinc-500 dark:text-zinc-400 italic ml-1 p-1">
                  <Loader2 className="w-3.5 h-3.5 animate-spin text-blue-500" />
                  <span>{m.thoughts ? 'Synthesizing answer...' : 'Analyzing ledger data...'}</span>
                </div>
              )}

              {/* 3. FINAL_RESPONSE Rendering (Markdown) */}
              {m.content && (
                <div
                  className={`p-3 rounded-2xl text-sm leading-relaxed ${
                    m.role === 'user'
                      ? 'bg-blue-600 text-white rounded-tr-none'
                      : 'bg-zinc-100 dark:bg-[#18181b] text-zinc-800 dark:text-zinc-200 rounded-tl-none border border-zinc-200 dark:border-zinc-800 shadow-sm'
                  }`}
                >
                  {m.role === 'model' ? (
                    <ErrorBoundary>
                      <div className="[&>p]:mb-2 [&>p:last-child]:mb-0 [&>ul]:list-disc [&>ul]:ml-5 [&>ul]:mb-2 [&>ol]:list-decimal [&>ol]:ml-5 [&>ol]:mb-2 [&>h3]:font-semibold [&>h3]:text-zinc-900 dark:[&>h3]:text-zinc-100 [&>h3]:mb-1 [&>h3]:mt-2 [&_code]:bg-black/5 dark:[&_code]:bg-black/40 [&_code]:px-1.5 [&_code]:py-0.5 [&_code]:rounded [&_table]:w-full [&_table]:text-xs [&_table]:my-2 [&_th]:text-left [&_th]:pb-1 [&_th]:border-b [&_th]:border-zinc-300 dark:[&_th]:border-zinc-700 [&_td]:py-1 [&_td]:pr-2">
                        <ReactMarkdown remarkPlugins={[remarkGfm]}>{m.content}</ReactMarkdown>
                      </div>
                    </ErrorBoundary>
                  ) : (
                    <div className="whitespace-pre-wrap">{m.content}</div>
                  )}
                </div>
              )}

              {/* 4. Follow-up Suggestions */}
              {m.role === 'model' && m.suggestions && m.suggestions.length > 0 && (
                <div className="flex flex-col gap-1.5 mt-1">
                  {m.suggestions.slice(0, 3).map((s, idx) => (
                    <button
                      key={idx}
                      type="button"
                      onClick={() => handleSend(null, s)}
                      disabled={isLoading}
                      className="text-left text-xs bg-blue-50 dark:bg-blue-900/20 hover:bg-blue-100 dark:hover:bg-blue-800/40 text-blue-700 dark:text-blue-300 px-3 py-2 rounded-lg border border-blue-200 dark:border-blue-800/40 transition-colors disabled:opacity-50 cursor-pointer"
                    >
                      {s}
                    </button>
                  ))}
                </div>
              )}
            </div>
          </div>
        ))}
        <div ref={bottomRef} />
      </div>

      {/* Multiline Auto-Resizing Input */}
      <form
        onSubmit={handleSend}
        className="p-4 border-t border-zinc-200 dark:border-zinc-800 flex items-end bg-zinc-50 dark:bg-[#09090b] relative"
      >
        <textarea
          ref={textareaRef}
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={handleKeyDown}
          disabled={isLoading}
          placeholder="Ask about portfolio, cashflow, or receivables..."
          rows={1}
          className="w-full bg-white dark:bg-[#141418] border border-zinc-300 dark:border-zinc-700 rounded-xl pl-4 pr-12 py-3 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500/40 focus:border-blue-500 text-zinc-900 dark:text-zinc-100 placeholder-zinc-500 dark:placeholder-zinc-400 resize-none overscroll-contain transition-all"
        />
        <button
          type="submit"
          aria-label="Send message"
          disabled={!input.trim() || isLoading}
          className="absolute right-6 bottom-6 p-2 bg-blue-600 hover:bg-blue-700 rounded-full text-white transition-colors disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
        >
          <Send className="w-4 h-4" />
        </button>
      </form>
    </aside>
  );
}
