import React, { useMemo } from 'react';
import ReactECharts from 'echarts-for-react';
import { useDashboard } from '../context/DashboardContext';
import { STANDARD_CHART_COLORS, formatBDT } from '../data/ledgerData';
import SortableCategoryBar from './SortableCategoryBar';

export default function ChartsSection({ selectedCategory, onSelectCategory }) {
  const { dataset, categories, darkMode } = useDashboard();

  const axisColor = darkMode ? '#a1a1aa' : '#52525b';
  const gridLineColor = darkMode ? '#27272a' : '#e4e4e7';
  const tooltipStyle = {
    backgroundColor: 'rgba(255, 255, 255, 0.96)',
    borderColor: '#e2e8f0',
    borderWidth: 1,
    textStyle: { color: '#0f172a', fontFamily: 'DM Sans, sans-serif', fontSize: 12 },
  };

  const trajectoryOption = useMemo(() => {
    const months = dataset.portfolioTrajectory.map((d) => d.month);
    const worth = dataset.portfolioTrajectory.map((d) => d.worth);
    const invested = dataset.portfolioTrajectory.map((d) => d.invested);

    return {
      color: STANDARD_CHART_COLORS,
      textStyle: { fontFamily: 'DM Sans, sans-serif' },
      tooltip: {
        ...tooltipStyle,
        trigger: 'axis',
        valueFormatter: (v) => formatBDT(v),
      },
      legend: {
        top: 0,
        right: 0,
        textStyle: { color: axisColor, fontSize: 12 },
      },
      grid: { left: 68, right: 24, top: 40, bottom: 32 },
      xAxis: {
        type: 'category',
        data: months,
        axisLine: { lineStyle: { color: gridLineColor } },
        axisLabel: { color: axisColor },
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: gridLineColor, type: 'dashed' } },
        axisLabel: {
          color: axisColor,
          formatter: (val) => `৳${(val / 100000).toFixed(0)}L`,
        },
      },
      series: [
        {
          name: 'Portfolio Worth',
          type: 'line',
          smooth: true,
          data: worth,
          lineStyle: { width: 3, color: '#3b82f6' },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: 'rgba(59, 130, 246, 0.28)' },
                { offset: 1, color: 'rgba(59, 130, 246, 0.01)' },
              ],
            },
          },
        },
        {
          name: 'Invested Cost',
          type: 'line',
          smooth: true,
          data: invested,
          lineStyle: { width: 2, type: 'dashed', color: '#10b981' },
        },
      ],
    };
  }, [dataset.portfolioTrajectory, darkMode, axisColor, gridLineColor]);

  const cashflowOption = useMemo(() => {
    const months = dataset.monthlyCashflow.map((m) => m.month);
    const income = dataset.monthlyCashflow.map((m) => m.income);
    const expense = dataset.monthlyCashflow.map((m) => m.expense);
    const savings = dataset.monthlyCashflow.map((m) => m.income - m.expense);

    return {
      color: ['#10b981', '#ef4444', '#3b82f6'],
      textStyle: { fontFamily: 'DM Sans, sans-serif' },
      tooltip: {
        ...tooltipStyle,
        trigger: 'axis',
        valueFormatter: (v) => formatBDT(v),
      },
      legend: {
        top: 0,
        right: 0,
        textStyle: { color: axisColor, fontSize: 12 },
      },
      grid: { left: 68, right: 24, top: 40, bottom: 32 },
      xAxis: {
        type: 'category',
        data: months,
        axisLine: { lineStyle: { color: gridLineColor } },
        axisLabel: { color: axisColor },
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: gridLineColor, type: 'dashed' } },
        axisLabel: {
          color: axisColor,
          formatter: (val) => `৳${(val / 1000).toFixed(0)}k`,
        },
      },
      series: [
        { name: 'Income (আয়)', type: 'bar', barMaxWidth: 28, itemStyle: { borderRadius: [4, 4, 0, 0] }, data: income },
        { name: 'Expense (ব্যয়)', type: 'bar', barMaxWidth: 28, itemStyle: { borderRadius: [4, 4, 0, 0] }, data: expense },
        { name: 'Net Saved', type: 'line', smooth: true, lineStyle: { width: 2.5 }, data: savings },
      ],
    };
  }, [dataset.monthlyCashflow, darkMode, axisColor, gridLineColor]);

  const allocationOption = useMemo(() => {
    const totals = categories.map((cat) => {
      const val = dataset.records
        .filter((r) => r.category === cat.id)
        .reduce((s, r) => s + Math.abs(Number(r.currentValue) || Number(r.invested) || 0), 0);
      return { ...cat, val };
    });

    return {
      color: totals.map((t) => t.color),
      textStyle: { fontFamily: 'DM Sans, sans-serif' },
      tooltip: {
        ...tooltipStyle,
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        valueFormatter: (v) => formatBDT(v),
      },
      grid: { left: 165, right: 32, top: 16, bottom: 28 },
      xAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: gridLineColor, type: 'dashed' } },
        axisLabel: {
          color: axisColor,
          formatter: (val) => (val >= 100000 ? `৳${(val / 100000).toFixed(1)}L` : `৳${(val / 1000).toFixed(0)}k`),
        },
      },
      yAxis: {
        type: 'category',
        inverse: true,
        data: totals.map((t) => t.label),
        axisLine: { lineStyle: { color: gridLineColor } },
        axisLabel: { color: axisColor, fontSize: 12 },
      },
      series: [
        {
          name: 'Exposure Volume',
          type: 'bar',
          barMaxWidth: 26,
          data: totals.map((t) => ({
            value: t.val,
            categoryId: t.id,
            itemStyle: {
              color: t.color,
              borderRadius: [0, 6, 6, 0],
              opacity: selectedCategory === 'All' || selectedCategory === t.id ? 1 : 0.35,
            },
          })),
        },
      ],
    };
  }, [categories, dataset.records, selectedCategory, darkMode, axisColor, gridLineColor]);

  const onAllocationEvents = {
    click: (params) => {
      const catId = params?.data?.categoryId;
      if (catId) {
        onSelectCategory(selectedCategory === catId ? 'All' : catId);
      }
    },
  };

  return (
    <section className="grid grid-cols-1 gap-6">
      <div className="bg-white dark:bg-[#0c0c0f] rounded-xl border border-zinc-200 dark:border-zinc-800 shadow-sm p-5">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
          <div>
            <h2 className="text-base font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
              Portfolio Worth vs. Invested Capital
            </h2>
            <p className="text-xs text-zinc-500 dark:text-zinc-400">
              6-month growth trajectory across all Takar Khata asset classes
            </p>
          </div>
        </div>
        <ReactECharts option={trajectoryOption} style={{ height: 300, width: '100%' }} notMerge />
      </div>

      <div className="bg-white dark:bg-[#0c0c0f] rounded-xl border border-zinc-200 dark:border-zinc-800 shadow-sm p-5">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
          <div>
            <h2 className="text-base font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
              Monthly Income vs. Expense (আয় ও ব্যয়)
            </h2>
            <p className="text-xs text-zinc-500 dark:text-zinc-400">
              Monthly recurring cashflow and net savings trend
            </p>
          </div>
        </div>
        <ReactECharts option={cashflowOption} style={{ height: 290, width: '100%' }} notMerge />
      </div>

      <div className="bg-white dark:bg-[#0c0c0f] rounded-xl border border-zinc-200 dark:border-zinc-800 shadow-sm p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
              Category Exposure & Interactive Ordering
            </h2>
            <p className="text-xs text-zinc-500 dark:text-zinc-400">
              Reorder category swatches with drag-and-drop or click a bar to filter the ledger table
            </p>
          </div>
          {selectedCategory !== 'All' && (
            <button
              type="button"
              onClick={() => onSelectCategory('All')}
              className="text-xs font-medium text-blue-600 dark:text-blue-400 hover:underline cursor-pointer"
            >
              Clear filter ({selectedCategory})
            </button>
          )}
        </div>
        <SortableCategoryBar
          selectedCategory={selectedCategory}
          onSelectCategory={onSelectCategory}
        />
        <ReactECharts
          option={allocationOption}
          onEvents={onAllocationEvents}
          style={{ height: 270, width: '100%' }}
          notMerge
        />
      </div>
    </section>
  );
}
