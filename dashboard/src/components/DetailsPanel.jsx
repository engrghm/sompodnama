import React from 'react';
import { format, parseISO } from 'date-fns';
import { X, CheckCircle2, AlertTriangle, Bot } from 'lucide-react';
import { formatBDT } from '../data/ledgerData';

export default function DetailsPanel({ record, onClose, onUpdateStatus, onAskGemini }) {
  if (!record) return null;

  const formattedDate = (() => {
    try {
      return format(parseISO(record.date), 'MMM dd, yyyy');
    } catch {
      return record.date;
    }
  })();

  return (
    <aside className="w-full lg:w-1/3 bg-white dark:bg-[#0c0c0f] border border-zinc-200 dark:border-zinc-800 rounded-xl shadow-sm p-5 flex flex-col gap-4 transition-all duration-300">
      <div className="flex items-start justify-between gap-3 border-b border-zinc-200 dark:border-zinc-800 pb-3">
        <div className="min-w-0">
          <div className="flex items-center gap-2 mb-1">
            <span className="font-mono text-xs text-zinc-500 bg-zinc-100 dark:bg-zinc-800 rounded px-1.5 py-0.5">
              {record.id}
            </span>
            <span className="text-xs font-medium text-blue-600 dark:text-blue-400">
              {record.category}
            </span>
          </div>
          <h3 className="text-lg font-semibold text-zinc-950 dark:text-zinc-50 truncate">
            {record.name}
          </h3>
        </div>
        <button
          type="button"
          onClick={onClose}
          aria-label="Close details panel"
          className="p-1.5 rounded-lg text-zinc-500 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-zinc-800 transition-colors cursor-pointer"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      <div className="grid grid-cols-1 gap-3">
        <div className="bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 rounded-md p-3">
          <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Venue / Counterparty</div>
          <div className="mt-1 text-sm font-medium text-zinc-950 dark:text-zinc-100">
            {record.venue}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div className="bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 rounded-md p-3">
            <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Current Value</div>
            <div className="mt-1 font-mono text-sm font-semibold text-zinc-950 dark:text-zinc-100">
              {formatBDT(record.currentValue)}
            </div>
          </div>
          <div className="bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 rounded-md p-3">
            <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Invested / Basis</div>
            <div className="mt-1 font-mono text-sm font-semibold text-zinc-950 dark:text-zinc-100">
              {formatBDT(record.invested)}
            </div>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div className="bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 rounded-md p-3">
            <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Net P&amp;L</div>
            <div
              className={`mt-1 font-mono text-sm font-semibold ${
                record.pnl >= 0
                  ? 'text-emerald-600 dark:text-emerald-400'
                  : 'text-rose-600 dark:text-rose-400'
              }`}
            >
              {record.pnl >= 0 ? '+' : ''}
              {formatBDT(record.pnl)}
            </div>
          </div>
          <div className="bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 rounded-md p-3">
            <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Entry Date</div>
            <div className="mt-1 text-sm font-medium text-zinc-950 dark:text-zinc-100">
              {formattedDate}
            </div>
          </div>
        </div>

        <div className="bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 rounded-md p-3">
          <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Notes &amp; Audit Trail</div>
          <p className="mt-1 text-xs leading-relaxed text-zinc-700 dark:text-zinc-300">
            {record.notes || 'No notes provided for this entry.'}
          </p>
        </div>
      </div>

      <div className="mt-auto pt-3 border-t border-zinc-200 dark:border-zinc-800 flex flex-col gap-2">
        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => onUpdateStatus(record.id, 'Verified')}
            className="inline-flex items-center justify-center gap-1.5 bg-emerald-500 hover:bg-emerald-600 text-white rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
          >
            <CheckCircle2 className="w-3.5 h-3.5" />
            Verify
          </button>
          <button
            type="button"
            onClick={() => onUpdateStatus(record.id, 'Flagged')}
            className="inline-flex items-center justify-center gap-1.5 bg-rose-500 hover:bg-rose-600 text-white rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
          >
            <AlertTriangle className="w-3.5 h-3.5" />
            Flag Review
          </button>
        </div>
        <button
          type="button"
          onClick={() => onAskGemini(record)}
          className="inline-flex items-center justify-center gap-1.5 bg-blue-600 hover:bg-blue-700 text-white rounded-[8px] px-4 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
        >
          <Bot className="w-3.5 h-3.5" />
          Ask Gemini about this record
        </button>
      </div>
    </aside>
  );
}
