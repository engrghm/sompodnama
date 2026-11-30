export const STANDARD_CHART_COLORS = [
  '#3b82f6',
  '#10b981',
  '#f59e0b',
  '#ef4444',
  '#8b5cf6',
  '#ec4899',
  '#06b6d4',
  '#84cc16',
  '#f97316',
  '#6366f1',
];

export const DEFAULT_CATEGORIES = [
  { id: 'Crypto', label: 'Crypto (ক্রিপ্টো)', color: '#3b82f6' },
  { id: 'Real Estate', label: 'Real Estate (জমি/ফ্ল্যাট)', color: '#10b981' },
  { id: 'Fixed Income', label: 'FDR / Sanchay / DPS', color: '#f59e0b' },
  { id: 'Business', label: 'Business (ব্যবসা)', color: '#8b5cf6' },
  { id: 'Daily Ledger', label: 'Daily আয়-ব্যয়', color: '#06b6d4' },
  { id: 'Receivables', label: 'পাওনা-দেনা', color: '#ec4899' },
];

export const SAMPLE_DATASET = {
  currency: 'BDT',
  usdBdtRate: 122,
  records: [
    {
      id: 'TK-1001',
      name: 'Bitcoin (BTC)',
      category: 'Crypto',
      type: 'Holding',
      venue: 'Binance & Trust Wallet',
      date: '2026-07-08',
      invested: 493124,
      currentValue: 530700,
      pnl: 37576,
      riskScore: 42,
      status: 'Verified',
      notes: '0.06 BTC across Binance spot and Trust Wallet cold storage.',
    },
    {
      id: 'TK-1002',
      name: 'Ethereum (ETH)',
      category: 'Crypto',
      type: 'Holding',
      venue: 'Binance',
      date: '2026-04-02',
      invested: 335195,
      currentValue: 371124,
      pnl: 35929,
      riskScore: 38,
      status: 'Verified',
      notes: '0.90 ETH accumulated at average $3,050.',
    },
    {
      id: 'TK-1003',
      name: 'Solana (SOL)',
      category: 'Crypto',
      type: 'Holding',
      venue: 'Bybit',
      date: '2026-11-01',
      invested: 138714,
      currentValue: 177327,
      pnl: 38613,
      riskScore: 58,
      status: 'Verified',
      notes: '8.5 SOL remaining after partial profit booking + 0.5 SOL staking reward.',
    },
    {
      id: 'TK-1004',
      name: 'Tether (USDT Reserve)',
      category: 'Crypto',
      type: 'Holding',
      venue: 'Binance',
      date: '2026-10-01',
      invested: 61000,
      currentValue: 61000,
      pnl: 0,
      riskScore: 10,
      status: 'Verified',
      notes: 'Dry powder liquid reserve for dip buying.',
    },
    {
      id: 'TK-2001',
      name: 'গ্রামের জমি (১০ শতাংশ)',
      category: 'Real Estate',
      type: 'Asset',
      venue: 'Registry Deed #4412',
      date: '2021-02-10',
      invested: 845000,
      currentValue: 1300000,
      pnl: 455000,
      riskScore: 18,
      status: 'Verified',
      notes: 'Includes BDT 800,000 purchase + BDT 45,000 registration & legal fees.',
    },
    {
      id: 'TK-2002',
      name: 'অংশীদারি দোকান (৩০% শেয়ার)',
      category: 'Business',
      type: 'Asset',
      venue: 'Uttara Sector 10',
      date: '2025-03-15',
      invested: 650000,
      currentValue: 860000,
      pnl: 210000,
      riskScore: 46,
      status: 'Verified',
      notes: 'Initial capital BDT 500k + inventory BDT 150k; BDT 210k profit distributed.',
    },
    {
      id: 'TK-3001',
      name: 'পরিবার সঞ্চয়পত্র',
      category: 'Fixed Income',
      type: 'Certificate',
      venue: 'Post Office',
      date: '2024-03-01',
      invested: 1000000,
      currentValue: 1189750,
      pnl: 189750,
      riskScore: 8,
      status: 'Verified',
      notes: '11.5% annual yield, 60 months term, 10% tax at source.',
    },
    {
      id: 'TK-3002',
      name: 'ব্যাংক এফডিআর (১২ মাস)',
      category: 'Fixed Income',
      type: 'Deposit',
      venue: 'BRAC Bank',
      date: '2026-01-15',
      invested: 500000,
      currentValue: 539120,
      pnl: 39120,
      riskScore: 12,
      status: 'Pending',
      notes: '10% rate, matures Jan 15, 2027. Auto-renew reminder enabled.',
    },
    {
      id: 'TK-4001',
      name: 'মাসিক বেতন ও ফ্রিল্যান্স আয়',
      category: 'Daily Ledger',
      type: 'Income',
      venue: 'Bank / bKash',
      date: '2026-11-05',
      invested: 0,
      currentValue: 145000,
      pnl: 145000,
      riskScore: 5,
      status: 'Verified',
      notes: 'November recurring salary and consulting invoice.',
    },
    {
      id: 'TK-4002',
      name: 'বাসা ভাড়া ও সংসার খরচ',
      category: 'Daily Ledger',
      type: 'Expense',
      venue: 'Cash / Card',
      date: '2026-11-12',
      invested: 58400,
      currentValue: 0,
      pnl: -58400,
      riskScore: 64,
      status: 'Verified',
      notes: 'Monthly rent, utilities, and groceries.',
    },
    {
      id: 'TK-4003',
      name: 'ডাক্তার ও ওষুধের খরচ',
      category: 'Daily Ledger',
      type: 'Expense',
      venue: 'bKash',
      date: '2026-11-21',
      invested: 6200,
      currentValue: 0,
      pnl: -6200,
      riskScore: 30,
      status: 'Verified',
      notes: 'Routine family checkup and pharmacy.',
    },
    {
      id: 'TK-5001',
      name: 'রহিম সাহেব (পাওনা)',
      category: 'Receivables',
      type: 'Receivable',
      venue: '01711-000111',
      date: '2026-10-18',
      invested: 75000,
      currentValue: 75000,
      pnl: 0,
      riskScore: 72,
      status: 'Pending',
      notes: 'Short-term personal loan given; promised settlement next month.',
    },
    {
      id: 'TK-5002',
      name: 'সাপ্লায়ার বকেয়া (দেনা)',
      category: 'Receivables',
      type: 'Payable',
      venue: '01819-222333',
      date: '2026-11-19',
      invested: 28000,
      currentValue: -28000,
      pnl: 0,
      riskScore: 54,
      status: 'Pending',
      notes: 'Shop inventory balance payable within 15 days.',
    },
  ],
  monthlyCashflow: [
    { month: 'Jun 2026', income: 128000, expense: 64500 },
    { month: 'Jul 2026', income: 136000, expense: 71200 },
    { month: 'Aug 2026', income: 132500, expense: 68900 },
    { month: 'Sep 2026', income: 158000, expense: 74300 },
    { month: 'Oct 2026', income: 141000, expense: 66800 },
    { month: 'Nov 2026', income: 145000, expense: 64600 },
  ],
  portfolioTrajectory: [
    { month: 'Jun 2026', worth: 3820000, invested: 3420000 },
    { month: 'Jul 2026', worth: 4050000, invested: 3560000 },
    { month: 'Aug 2026', worth: 4215000, invested: 3680000 },
    { month: 'Sep 2026', worth: 4490000, invested: 3740000 },
    { month: 'Oct 2026', worth: 4725000, invested: 3890000 },
    { month: 'Nov 2026', worth: 5075021, invested: 4023033 },
  ],
};

export function formatBDT(value) {
  const num = Number(value) || 0;
  const sign = num < 0 ? '-' : '';
  return (
    sign +
    '৳' +
    new Intl.NumberFormat('en-IN', {
      maximumFractionDigits: 0,
    }).format(Math.abs(Math.round(num)))
  );
}

export function parseTakarKhataBackup(raw) {
  const ledger = raw?.app === 'coin-khata' && raw?.ledger ? raw.ledger : raw;
  if (!ledger || (!Array.isArray(ledger.tx) && !Array.isArray(ledger.assets))) {
    throw new Error('Invalid Takar Khata / Sompodnama JSON backup structure.');
  }

  const rate = Number(ledger.rates?.USDT || ledger.rates?.USD || ledger.fx || 122);
  const records = [];

  if (Array.isArray(ledger.tx)) {
    const grouped = {};
    for (const t of ledger.tx) {
      if (!t?.coin) continue;
      const key = t.coin;
      if (!grouped[key]) {
        grouped[key] = { qty: 0, costUsd: 0, venue: t.venue || 'Wallet', date: t.date || '2026-11-01' };
      }
      if (t.type === 'buy' || t.type === 'income') {
        grouped[key].qty += Number(t.qty) || 0;
        grouped[key].costUsd += (Number(t.qty) || 0) * (Number(t.price) || 0) + (Number(t.fee) || 0);
      } else if (t.type === 'sell') {
        grouped[key].qty = Math.max(0, grouped[key].qty - (Number(t.qty) || 0));
      }
      if (t.date && t.date > grouped[key].date) grouped[key].date = t.date;
    }

    Object.entries(grouped).forEach(([coin, info], idx) => {
      if (info.qty <= 0) return;
      const liveP = Number(ledger.prices?.[coin]?.p) || (info.costUsd / info.qty || 1);
      const invested = Math.round(info.costUsd * rate);
      const currentValue = Math.round(info.qty * liveP * rate);
      records.push({
        id: `IMP-C-${idx + 1}`,
        name: `${coin} Holding`,
        category: 'Crypto',
        type: 'Holding',
        venue: info.venue,
        date: info.date,
        invested,
        currentValue,
        pnl: currentValue - invested,
        riskScore: coin === 'USDT' || coin === 'USDC' ? 10 : 45,
        status: 'Verified',
        notes: `Imported ${info.qty.toFixed(4)} ${coin} from Takar Khata backup.`,
      });
    });
  }

  if (Array.isArray(ledger.assets)) {
    ledger.assets.forEach((a, idx) => {
      const entries = Array.isArray(a.entries) ? a.entries : [];
      const invested = entries
        .filter((e) => e.type === 'invest' || e.type === 'expense')
        .reduce((s, e) => s + (Number(e.amount) || 0), 0);
      const valEntry = [...entries].reverse().find((e) => e.type === 'value');
      const currentValue = valEntry ? Number(valEntry.amount) : invested;
      const isInst = ['fdr', 'sanchay', 'dps'].includes(a.kind);
      records.push({
        id: `IMP-A-${idx + 1}`,
        name: a.name || 'Unnamed Asset',
        category: isInst ? 'Fixed Income' : a.kind === 'business' ? 'Business' : 'Real Estate',
        type: isInst ? 'Deposit' : 'Asset',
        venue: a.loc || 'Personal',
        date: a.date || '2026-01-01',
        invested,
        currentValue,
        pnl: currentValue - invested,
        riskScore: isInst ? 12 : 28,
        status: a.sale ? 'Settled' : 'Verified',
        notes: a.note || `Imported ${a.kind} asset.`,
      });
    });
  }

  return {
    ...SAMPLE_DATASET,
    usdBdtRate: rate,
    records: records.length ? records : SAMPLE_DATASET.records,
    importedAt: new Date().toISOString(),
  };
}

export function computeKpis(records, monthlyCashflow) {
  const holdings = records.filter((r) => !['Daily Ledger', 'Receivables'].includes(r.category));
  const netWorth = holdings.reduce((sum, r) => sum + (Number(r.currentValue) || 0), 0);
  const totalInvested = holdings.reduce((sum, r) => sum + (Number(r.invested) || 0), 0);
  const totalPnl = holdings.reduce((sum, r) => sum + (Number(r.pnl) || 0), 0);
  const pnlPct = totalInvested > 0 ? (totalPnl / totalInvested) * 100 : 0;

  const latestMonth = monthlyCashflow[monthlyCashflow.length - 1] || { income: 0, expense: 0 };
  const prevMonth = monthlyCashflow[monthlyCashflow.length - 2] || latestMonth;
  const netCashflow = latestMonth.income - latestMonth.expense;
  const prevCashflow = prevMonth.income - prevMonth.expense;
  const cashflowDelta = prevCashflow !== 0 ? ((netCashflow - prevCashflow) / Math.abs(prevCashflow)) * 100 : 0;

  const receivables = records
    .filter((r) => r.category === 'Receivables')
    .reduce((sum, r) => sum + (Number(r.currentValue) || 0), 0);

  return {
    netWorth,
    totalInvested,
    totalPnl,
    pnlPct,
    netCashflow,
    cashflowDelta,
    receivables,
    pendingCount: records.filter((r) => r.status === 'Pending').length,
  };
}
