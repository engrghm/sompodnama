import React, { createContext, useContext, useState, useEffect, useMemo } from 'react';
import {
  DEFAULT_CATEGORIES,
  SAMPLE_DATASET,
  computeKpis,
  parseTakarKhataBackup,
} from '../data/ledgerData';

const DashboardContext = createContext(null);

const STORAGE_KEY = 'tk-dashboard-dataset-v1';

export function DashboardProvider({ children }) {
  const [darkMode, setDarkMode] = useState(true);
  const [dataset, setDataset] = useState(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved) return JSON.parse(saved);
    } catch {
      // ignore storage read error
    }
    return SAMPLE_DATASET;
  });
  const [categories, setCategories] = useState(DEFAULT_CATEGORIES);

  useEffect(() => {
    const root = document.documentElement;
    if (darkMode) root.classList.add('dark');
    else root.classList.remove('dark');
  }, [darkMode]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(dataset));
    } catch {
      // ignore storage write error
    }
  }, [dataset]);

  const toggleDarkMode = () => setDarkMode((prev) => !prev);

  const updateRecordStatus = (id, status) => {
    setDataset((prev) => ({
      ...prev,
      records: prev.records.map((r) => (r.id === id ? { ...r, status } : r)),
    }));
  };

  const importBackup = (jsonObj) => {
    const parsed = parseTakarKhataBackup(jsonObj);
    setDataset(parsed);
    return parsed;
  };

  const resetSampleData = () => {
    setDataset(SAMPLE_DATASET);
    setCategories(DEFAULT_CATEGORIES);
  };

  const kpis = useMemo(
    () => computeKpis(dataset.records, dataset.monthlyCashflow),
    [dataset.records, dataset.monthlyCashflow],
  );

  const value = {
    darkMode,
    toggleDarkMode,
    dataset,
    categories,
    setCategories,
    updateRecordStatus,
    importBackup,
    resetSampleData,
    kpis,
  };

  return <DashboardContext.Provider value={value}>{children}</DashboardContext.Provider>;
}

export function useDashboard() {
  const ctx = useContext(DashboardContext);
  if (!ctx) throw new Error('useDashboard must be used within DashboardProvider');
  return ctx;
}
