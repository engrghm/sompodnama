import React from 'react';
import {
  Wallet,
  TrendingUp,
  TrendingDown,
  ArrowUpRight,
  ArrowDownRight,
  Users,
  PiggyBank,
} from 'lucide-react';
import { useDashboard } from '../context/DashboardContext';
import { formatBDT } from '../data/ledgerData';

export default function KpiCards() {
  const { kpis } = useDashboard();

  const cards = [
    {
      title: 'Total Portfolio Worth',
      value: formatBDT(kpis.netWorth),
      sub: `Invested: ${formatBDT(kpis.totalInvested)}`,
      trend: `${kpis.pnlPct >= 0 ? '+' : ''}${kpis.pnlPct.toFixed(1)}%`,
      positive: kpis.pnlPct >= 0,
      icon: Wallet,
    },
    {
      title: 'Total Profit / Loss',
      value: `${kpis.totalPnl >= 0 ? '+' : ''}${formatBDT(kpis.totalPnl)}`,
      sub: 'Crypto, real estate & deposits',
      trend: kpis.totalPnl >= 0 ? 'Net Gain' : 'Net Loss',
      positive: kpis.totalPnl >= 0,
      icon: PiggyBank,
    },
    {
      title: 'Monthly Net Cashflow',
      value: formatBDT(kpis.netCashflow),
      sub: 'Latest month (আয় − ব্যয়)',
      trend: `${kpis.cashflowDelta >= 0 ? '+' : ''}${kpis.cashflowDelta.toFixed(1)}% MoM`,
      positive: kpis.cashflowDelta >= 0,
      icon: kpis.netCashflow >= 0 ? TrendingUp : TrendingDown,
    },
    {
      title: 'Net Receivables (পাওনা-দেনা)',
      value: formatBDT(kpis.receivables),
      sub: `${kpis.pendingCount} pending items in ledger`,
      trend: kpis.receivables >= 0 ? 'Receivable' : 'Payable',
      positive: kpis.receivables >= 0,
      icon: Users,
    },
  ];

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
      {cards.map((c) => {
        const Icon = c.icon;
        const TrendIcon = c.positive ? ArrowUpRight : ArrowDownRight;
        return (
          <div
            key={c.title}
            className="bg-white dark:bg-[#0c0c0f] border border-zinc-200 dark:border-zinc-800 rounded-xl p-5 shadow-sm transition-all duration-200 hover:border-zinc-300 dark:hover:border-zinc-700"
          >
            <div className="flex items-center justify-between gap-2 mb-3">
              <span className="text-xs font-medium text-zinc-500 dark:text-zinc-400">
                {c.title}
              </span>
              <div className="p-2 rounded-lg bg-zinc-100 dark:bg-zinc-900 border border-zinc-200 dark:border-zinc-800 text-zinc-700 dark:text-zinc-300">
                <Icon className="w-4 h-4" />
              </div>
            </div>
            <div className="flex items-baseline justify-between gap-2 flex-wrap">
              <span className="text-2xl font-bold font-mono tracking-tight text-zinc-950 dark:text-zinc-50">
                {c.value}
              </span>
              <span
                className={`inline-flex items-center gap-0.5 px-2 py-0.5 rounded-full text-xs font-medium ${
                  c.positive
                    ? 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-400'
                    : 'bg-rose-100 text-rose-700 dark:bg-rose-900/30 dark:text-rose-400'
                }`}
              >
                <TrendIcon className="w-3 h-3" />
                {c.trend}
              </span>
            </div>
            <p className="mt-2 text-xs text-zinc-500 dark:text-zinc-400">{c.sub}</p>
          </div>
        );
      })}
    </div>
  );
}
