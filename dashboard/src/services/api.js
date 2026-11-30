import axios from 'axios';

const api = axios.create({
  baseURL: '/api',
  timeout: 10000,
});

export async function fetchBackendHealth() {
  try {
    const { data } = await api.get('/health');
    return { ok: true, ...data };
  } catch (err) {
    return {
      ok: false,
      mode: 'offline',
      error: err?.response?.data?.error || err.message || 'API unreachable',
    };
  }
}

export async function syncLedgerSnapshot(records) {
  const { data } = await api.post('/ledger/sync', { records });
  return data;
}

export default api;
