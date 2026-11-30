import React, { useState, useMemo, useRef, useEffect } from 'react';
import { format, parseISO } from 'date-fns';
import {
  Filter,
  Calendar,
  Search,
  ChevronDown,
  ChevronsLeft,
  ChevronLeft,
  ChevronRight,
  ChevronsRight,
} from 'lucide-react';
import { useDashboard } from '../context/DashboardContext';
import { formatBDT } from '../data/ledgerData';

const PAGE_SIZE = 8;

export default function LedgerTable({
  selectedCategory,
  onSelectCategory,
  selectedRecord,
  onSelectRecord,
}) {
  const { dataset, categories } = useDashboard();
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('All');
  const [dateWindow, setDateWindow] = useState('All');
  const [openMenu, setOpenMenu] = useState(null);
  const [page, setPage] = useState(1);
  const menuRef = useRef(null);

  useEffect(() => {
    const onDocClick = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) {
        setOpenMenu(null);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, []);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return dataset.records.filter((r) => {
      if (selectedCategory !== 'All' && r.category !== selectedCategory) return false;
      if (statusFilter !== 'All' && r.status !== statusFilter) return false;
      if (dateWindow === '2026' && !r.date.startsWith('2026')) return false;
      if (dateWindow === 'Nov2026' && !r.date.startsWith('2026-11')) return false;
      if (
        q &&
        !r.name.toLowerCase().includes(q) &&
        !r.id.toLowerCase().includes(q) &&
        !r.venue.toLowerCase().includes(q)
      ) {
        return false;
      }
      return true;
    });
  }, [dataset.records, selectedCategory, statusFilter, dateWindow, search]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const rows = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  useEffect(() => {
    setPage(1);
  }, [selectedCategory, statusFilter, dateWindow, search]);

  const formatDate = (d) => {
    try {
      return format(parseISO(d), 'MMM dd, yyyy');
    } catch {
      return d;
    }
  };

  const riskFillClass = (score) => {
    if (score < 30) return 'bg-emerald-500';
    if (score < 60) return 'bg-orange-400';
    return 'bg-rose-500';
  };

  const statusBadge = (status) => {
    if (status === 'Verified' || status === 'Settled') {
      return 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-400';
    }
    if (status === 'Flagged') {
      return 'bg-rose-100 text-rose-700 dark:bg-rose-900/30 dark:text-rose-400';
    }
    return 'bg-amber-100 text-amber-800 dark:bg-amber-900/30 dark:text-amber-300';
  };

  return (
    <div
      className={`${
        selectedRecord ? 'w-full lg:w-2/3' : 'w-full'
      } transition-all duration-300 bg-white dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-800 rounded-[12px] overflow-visible shadow-sm`}
    >
      {/* Toolbar with relative z-30 so dropdowns stay above sticky table headers */}
      <div
        ref={menuRef}
        className="relative z-30 flex flex-wrap items-center justify-between gap-3 p-4 border-b border-zinc-200 dark:border-zinc-800"
      >
        <div className="relative flex-1 min-w-[200px] max-w-sm">
          <Search className="w-4 h-4 text-zinc-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search ID, asset, or venue..."
            className="w-full bg-white dark:bg-[#09090b] border border-zinc-200 dark:border-zinc-800 rounded-[8px] pl-9 pr-3 py-2 text-sm text-zinc-950 dark:text-zinc-100 placeholder-zinc-400 focus:outline-none focus:ring-2 focus:ring-blue-500/50 focus:border-blue-500 transition-all"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {/* Category Filter Dropdown */}
          <div className="relative">
            <button
              type="button"
              onClick={() => setOpenMenu(openMenu === 'cat' ? null : 'cat')}
              className="inline-flex items-center gap-1.5 bg-white dark:bg-[#262626] hover:bg-zinc-50 dark:hover:bg-zinc-800 text-zinc-700 dark:text-zinc-200 border border-zinc-200 dark:border-zinc-700 rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
            >
              <Filter className="w-3.5 h-3.5" />
              <span>Filter: {selectedCategory}</span>
              <ChevronDown className="w-3.5 h-3.5" />
            </button>
            {openMenu === 'cat' && (
              <div className="absolute right-0 mt-1.5 w-52 bg-white dark:bg-[#0c0c0f] shadow-lg border border-zinc-200 dark:border-zinc-800 rounded-[12px] py-1 z-30">
                {['All', ...categories.map((c) => c.id)].map((cat) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => {
                      onSelectCategory(cat);
                      setOpenMenu(null);
                    }}
                    className={`w-full text-left px-3 py-2 text-xs transition-colors cursor-pointer ${
                      selectedCategory === cat
                        ? 'bg-blue-50 dark:bg-blue-900/30 text-blue-600 dark:text-blue-400 font-semibold'
                        : 'text-zinc-700 dark:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-zinc-800'
                    }`}
                  >
                    {cat}
                  </button>
                ))}
              </div>
            )}
          </div>

          {/* Status Filter Dropdown */}
          <div className="relative">
            <button
              type="button"
              onClick={() => setOpenMenu(openMenu === 'status' ? null : 'status')}
              className="inline-flex items-center gap-1.5 bg-white dark:bg-[#262626] hover:bg-zinc-50 dark:hover:bg-zinc-800 text-zinc-700 dark:text-zinc-200 border border-zinc-200 dark:border-zinc-700 rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
            >
              <span>Status: {statusFilter}</span>
              <ChevronDown className="w-3.5 h-3.5" />
            </button>
            {openMenu === 'status' && (
              <div className="absolute right-0 mt-1.5 w-40 bg-white dark:bg-[#0c0c0f] shadow-lg border border-zinc-200 dark:border-zinc-800 rounded-[12px] py-1 z-30">
                {['All', 'Verified', 'Pending', 'Flagged'].map((st) => (
                  <button
                    key={st}
                    type="button"
                    onClick={() => {
                      setStatusFilter(st);
                      setOpenMenu(null);
                    }}
                    className={`w-full text-left px-3 py-2 text-xs transition-colors cursor-pointer ${
                      statusFilter === st
                        ? 'bg-blue-50 dark:bg-blue-900/30 text-blue-600 dark:text-blue-400 font-semibold'
                        : 'text-zinc-700 dark:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-zinc-800'
                    }`}
                  >
                    {st}
                  </button>
                ))}
              </div>
            )}
          </div>

          {/* Date Filter Dropdown */}
          <div className="relative">
            <button
              type="button"
              onClick={() => setOpenMenu(openMenu === 'date' ? null : 'date')}
              className="inline-flex items-center gap-1.5 bg-white dark:bg-[#262626] hover:bg-zinc-50 dark:hover:bg-zinc-800 text-zinc-700 dark:text-zinc-200 border border-zinc-200 dark:border-zinc-700 rounded-[8px] px-3 py-2 text-xs font-medium transition-colors shadow-sm cursor-pointer"
            >
              <Calendar className="w-3.5 h-3.5" />
              <span>Date: {dateWindow}</span>
              <ChevronDown className="w-3.5 h-3.5" />
            </button>
            {openMenu === 'date' && (
              <div className="absolute right-0 mt-1.5 w-44 bg-white dark:bg-[#0c0c0f] shadow-lg border border-zinc-200 dark:border-zinc-800 rounded-[12px] py-1 z-30">
                {[
                  { id: 'All', label: 'All Dates' },
                  { id: '2026', label: 'Year 2026' },
                  { id: 'Nov2026', label: 'Nov 2026' },
                ].map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => {
                      setDateWindow(opt.id);
                      setOpenMenu(null);
                    }}
                    className={`w-full text-left px-3 py-2 text-xs transition-colors cursor-pointer ${
                      dateWindow === opt.id
                        ? 'bg-blue-50 dark:bg-blue-900/30 text-blue-600 dark:text-blue-400 font-semibold'
                        : 'text-zinc-700 dark:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-zinc-800'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Scrollable Table Body */}
      <div className="overflow-x-auto max-h-[460px] overflow-y-auto">
        <table className="w-full text-left border-collapse text-sm">
          <thead className="sticky top-0 bg-zinc-100 dark:bg-zinc-900 z-10 text-zinc-500 dark:text-zinc-400 text-xs uppercase tracking-wider">
            <tr className="border-b border-zinc-200 dark:border-zinc-800">
              <th className="py-3 px-4 font-semibold">ID</th>
              <th className="py-3 px-4 font-semibold">Asset / Entry</th>
              <th className="py-3 px-4 font-semibold">Date</th>
              <th className="py-3 px-4 font-semibold text-right">Current Value</th>
              <th className="py-3 px-4 font-semibold text-right">Net P&amp;L</th>
              <th className="py-3 px-4 font-semibold">Risk / Weight</th>
              <th className="py-3 px-4 font-semibold">Status</th>
            </tr>
          </thead>
          <tbody>
            {rows.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-12 text-center text-sm text-zinc-500 dark:text-zinc-400">
                  No matching ledger records found for the current filters.
                </td>
              </tr>
            ) : (
              rows.map((r) => {
                const isSelected = selectedRecord?.id === r.id;
                return (
                  <tr
                    key={r.id}
                    onClick={() => onSelectRecord(isSelected ? null : r)}
                    className={`border-b border-zinc-100 dark:border-zinc-800 cursor-pointer transition-colors ${
                      isSelected
                        ? 'bg-blue-50 dark:bg-blue-900/40 hover:bg-blue-100 dark:hover:bg-blue-900/60'
                        : 'text-zinc-900 dark:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-zinc-800'
                    }`}
                  >
                    <td className="py-3 px-4 whitespace-nowrap">
                      <span className="font-mono text-xs text-zinc-500 bg-zinc-100 dark:bg-zinc-800 rounded px-1.5 py-0.5">
                        {r.id}
                      </span>
                    </td>
                    <td className="py-3 px-4">
                      <div className="font-medium text-zinc-950 dark:text-zinc-100">{r.name}</div>
                      <div className="text-xs text-zinc-500 dark:text-zinc-400">
                        {r.category} · {r.venue}
                      </div>
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap text-xs text-zinc-500 dark:text-zinc-400">
                      {formatDate(r.date)}
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap text-right font-mono font-medium">
                      {formatBDT(r.currentValue)}
                    </td>
                    <td
                      className={`py-3 px-4 whitespace-nowrap text-right font-mono font-medium ${
                        r.pnl >= 0
                          ? 'text-emerald-600 dark:text-emerald-400'
                          : 'text-rose-600 dark:text-rose-400'
                      }`}
                    >
                      {r.pnl >= 0 ? '+' : ''}
                      {formatBDT(r.pnl)}
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap">
                      <div className="flex items-center gap-2">
                        <div className="w-20 h-2 bg-zinc-200 dark:bg-zinc-700 rounded-full overflow-hidden">
                          <div
                            className={`h-full rounded-full ${riskFillClass(r.riskScore)}`}
                            style={{ width: `${Math.min(100, Math.max(4, r.riskScore))}%` }}
                          />
                        </div>
                        <span className="font-mono text-xs text-zinc-500 dark:text-zinc-400">
                          {r.riskScore}%
                        </span>
                      </div>
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap">
                      <span
                        className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-medium ${statusBadge(
                          r.status,
                        )}`}
                      >
                        {r.status}
                      </span>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination Controls (Icon-only buttons as specified) */}
      <div className="flex items-center justify-between px-4 py-3 border-t border-zinc-200 dark:border-zinc-800 text-xs text-zinc-500 dark:text-zinc-400">
        <span>
          Showing {rows.length ? (safePage - 1) * PAGE_SIZE + 1 : 0}–
          {(safePage - 1) * PAGE_SIZE + rows.length} of {filtered.length} records
        </span>
        <div className="flex items-center gap-1">
          <button
            type="button"
            aria-label="First page"
            disabled={safePage <= 1}
            onClick={() => setPage(1)}
            className="p-1.5 rounded-md border border-zinc-200 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors cursor-pointer"
          >
            <ChevronsLeft className="w-4 h-4" />
          </button>
          <button
            type="button"
            aria-label="Previous page"
            disabled={safePage <= 1}
            onClick={() => setPage((p) => Math.max(1, p - 1))}
            className="p-1.5 rounded-md border border-zinc-200 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors cursor-pointer"
          >
            <ChevronLeft className="w-4 h-4" />
          </button>
          <span className="px-2 font-mono">
            {safePage} / {totalPages}
          </span>
          <button
            type="button"
            aria-label="Next page"
            disabled={safePage >= totalPages}
            onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
            className="p-1.5 rounded-md border border-zinc-200 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors cursor-pointer"
          >
            <ChevronRight className="w-4 h-4" />
          </button>
          <button
            type="button"
            aria-label="Last page"
            disabled={safePage >= totalPages}
            onClick={() => setPage(totalPages)}
            className="p-1.5 rounded-md border border-zinc-200 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors cursor-pointer"
          >
            <ChevronsRight className="w-4 h-4" />
          </button>
        </div>
      </div>
    </div>
  );
}
