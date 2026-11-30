import React, { useState, useEffect, useRef } from 'react';
import {
  Sun,
  Moon,
  Bot,
  Upload,
  RotateCcw,
  BarChart3,
  Table2,
  LayoutDashboard,
} from 'lucide-react';
import { DashboardProvider, useDashboard } from './context/DashboardContext';
import { fetchBackendHealth, syncLedgerSnapshot } from './services/api';
import KpiCards from './components/KpiCards';
import ChartsSection from './components/ChartsSection';
import LedgerTable from './components/LedgerTable';
import DetailsPanel from './components/DetailsPanel';
import ChatPanel from './components/ChatPanel';

function DashboardShell() {
  const {
    darkMode,
    toggleDarkMode,
    dataset,
    updateRecordStatus,
    importBackup,
    resetSampleData,
  } = useDashboard();

  const [activeTab, setActiveTab] = useState('all');
  const [selectedCategory, setSelectedCategory] = useState('All');
  const [selectedRecordId, setSelectedRecordId] = useState(null);
  const [chatOpen, setChatOpen] = useState(false);
  const [pendingPrompt, setPendingPrompt] = useState(null);
  const [backendStatus, setBackendStatus] = useState({ ok: false, mode: 'checking' });
  const [bannerMsg, setBannerMsg] = useState(null);
  const fileRef = useRef(null);

  useEffect(() => {
    let alive = true;
    fetchBackendHealth().then((res) => {
      if (alive) setBackendStatus(res);
    });
    return () => {
      alive = false;
    };
  }, []);

  const selectedRecord =
    dataset.records.find((r) => r.id === selectedRecordId) || null;

  const handleImportFile = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      const parsed = importBackup(JSON.parse(text));
      await syncLedgerSnapshot(parsed.records).catch(() => {});
      setBannerMsg({
        type: 'success',
        text: `Imported ${parsed.records.length} records from ${file.name}.`,
      });
      setSelectedRecordId(null);
    } catch (err) {
      setBannerMsg({
        type: 'error',
        text: err.message || 'Could not parse JSON backup file.',
      });
    } finally {
      e.target.value = '';
    }
  };

  const handleAskGemini = (record) => {
    setPendingPrompt(
      `Analyze record ${record.id} (${record.name}) in category ${record.category} with current value ৳${record.currentValue} and net P&L ৳${record.pnl}.`,
    );
    setChatOpen(true);
  };

  return (
    <div className="min-h-screen bg-zinc-50 dark:bg-[#09090b] text-zinc-950 dark:text-zinc-50 transition-colors duration-200">
      <div className="max-w-[1600px] mx-auto p-4 sm:p-6 space-y-6">
        {/* Header Row */}
        <header className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center gap-2.5">
              <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight text-zinc-950 dark:text-zinc-50">
                Takar Khata Analytics
              </h1>
              <span
                className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-medium border ${
                  backendStatus.ok
                    ? 'bg-emerald-50 dark:bg-emerald-900/20 border-emerald-200 dark:border-emerald-800/40 text-emerald-700 dark:text-emerald-300'
                    : 'bg-amber-50 dark:bg-amber-900/20 border-amber-200 dark:border-amber-800/40 text-amber-800 dark:text-amber-300'
                }`}
              >
                <span
                  className={`w-1.5 h-1.5 rounded-full ${
                    backendStatus.ok ? 'bg-emerald-500' : 'bg-amber-500'
                  }`}
                />
                {backendStatus.mode === 'bigquery'
                  ? 'BigQuery + Gemini Live'
                  : backendStatus.ok
                  ? 'Local Analytics API'
                  : 'Offline Preview'}
              </span>
            </div>
            <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400">
              টাকার খাতা — Portfolio, Income/Expense &amp; Receivables Interactive Data App
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <input
              ref={fileRef}
              type="file"
              accept=".json,application/json"
              onChange={handleImportFile}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => fileRef.current?.click()}
              className="inline-flex items-center gap-1.5 bg-white dark:bg-[#262626] hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-700 dark:text-zinc-200 border border-zinc-200 dark:border-zinc-700 rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
            >
              <Upload className="w-3.5 h-3.5" />
              Import Backup JSON
            </button>
            <button
              type="button"
              onClick={() => {
                resetSampleData();
                setSelectedCategory('All');
                setSelectedRecordId(null);
                setBannerMsg({ type: 'info', text: 'Restored sample Takar Khata dataset.' });
              }}
              className="inline-flex items-center gap-1.5 bg-white dark:bg-[#262626] hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-700 dark:text-zinc-200 border border-zinc-200 dark:border-zinc-700 rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset Sample
            </button>
            <button
              type="button"
              onClick={() => setChatOpen((o) => !o)}
              className="inline-flex items-center gap-1.5 bg-[#059669] hover:bg-[#047857] text-white rounded-[8px] px-4 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
            >
              <Bot className="w-4 h-4" />
              Ask Gemini AI
            </button>
            <button
              type="button"
              onClick={toggleDarkMode}
              aria-label="Toggle dark mode"
              className="p-2 rounded-[8px] bg-white dark:bg-[#262626] hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-700 dark:text-zinc-200 border border-zinc-200 dark:border-zinc-700 transition-colors shadow-sm cursor-pointer"
            >
              {darkMode ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
            </button>
          </div>
        </header>

        {/* Status Alert Banner */}
        {bannerMsg && (
          <div
            className={`rounded-lg p-3.5 text-xs flex items-center justify-between gap-3 border ${
              bannerMsg.type === 'error'
                ? 'bg-rose-50 dark:bg-rose-900/20 border-rose-200 dark:border-rose-800/30 text-rose-800 dark:text-rose-300'
                : bannerMsg.type === 'success'
                ? 'bg-emerald-50 dark:bg-emerald-900/20 border-emerald-200 dark:border-emerald-800/30 text-emerald-800 dark:text-emerald-300'
                : 'bg-blue-50 dark:bg-blue-900/20 border-blue-200 dark:border-blue-800/30 text-blue-800 dark:text-blue-300'
            }`}
          >
            <span>{bannerMsg.text}</span>
            <button
              type="button"
              onClick={() => setBannerMsg(null)}
              className="font-medium underline cursor-pointer"
            >
              Dismiss
            </button>
          </div>
        )}

        {/* Navigation Underline Tabs */}
        <nav className="flex items-center gap-6 border-b border-zinc-200 dark:border-zinc-800">
          {[
            { id: 'all', label: 'Full Dashboard', icon: LayoutDashboard },
            { id: 'charts', label: 'Analytics Charts', icon: BarChart3 },
            { id: 'ledger', label: 'Ledger Explorer', icon: Table2 },
          ].map((tab) => {
            const Icon = tab.icon;
            const active = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => setActiveTab(tab.id)}
                className={`inline-flex items-center gap-2 pb-3 text-sm font-medium border-b-2 transition-colors cursor-pointer ${
                  active
                    ? 'border-[#3b82f6] text-[#2563eb] dark:text-[#60a5fa]'
                    : 'border-transparent text-zinc-500 hover:text-[#334155] dark:hover:text-[#e2e8f0] hover:border-[#3b82f6]'
                }`}
              >
                <Icon className="w-4 h-4" />
                {tab.label}
              </button>
            );
          })}
        </nav>

        {/* KPI Cards Row */}
        <KpiCards />

        {/* Charts Section (1 Chart Per Row) */}
        {(activeTab === 'all' || activeTab === 'charts') && (
          <ChartsSection
            selectedCategory={selectedCategory}
            onSelectCategory={setSelectedCategory}
          />
        )}

        {/* Main Content Split: Primary Table + Conditional Details Panel */}
        {(activeTab === 'all' || activeTab === 'ledger') && (
          <section className="flex flex-col lg:flex-row gap-6 items-start">
            <LedgerTable
              selectedCategory={selectedCategory}
              onSelectCategory={setSelectedCategory}
              selectedRecord={selectedRecord}
              onSelectRecord={(rec) => setSelectedRecordId(rec ? rec.id : null)}
            />
            <DetailsPanel
              record={selectedRecord}
              onClose={() => setSelectedRecordId(null)}
              onUpdateStatus={(id, status) => {
                updateRecordStatus(id, status);
                setBannerMsg({
                  type: status === 'Flagged' ? 'error' : 'success',
                  text: `Record ${id} marked as ${status}.`,
                });
              }}
              onAskGemini={handleAskGemini}
            />
          </section>
        )}
      </div>

      {/* Gemini Data Analytics Slide-over Chat Panel */}
      <ChatPanel
        isOpen={chatOpen}
        onClose={() => setChatOpen(false)}
        contextText={
          selectedRecord
            ? `${selectedRecord.id} (${selectedRecord.name}, ${selectedRecord.category})`
            : selectedCategory !== 'All'
            ? `Category: ${selectedCategory}`
            : ''
        }
        pendingPrompt={pendingPrompt}
        onConsumePrompt={() => setPendingPrompt(null)}
        backendStatus={backendStatus}
      />
    </div>
  );
}

export default function App() {
  return (
    <DashboardProvider>
      <DashboardShell />
    </DashboardProvider>
  );
}
