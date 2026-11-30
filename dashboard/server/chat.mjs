import { DataChatServiceClient } from '@google-cloud/geminidataanalytics/build/src/v1beta/index.js';
import cors from 'cors';
import 'dotenv/config';
import express from 'express';

const app = express();
app.use(cors());
app.use(express.json({ limit: '2mb' }));

const PROJECT_ID = process.env.GOOGLE_CLOUD_PROJECT || '';
const DATASET_ID = process.env.BIGQUERY_DATASET || '';
const TABLE_ID = process.env.BIGQUERY_TABLE || '';
const HAS_BQ_CONFIG = Boolean(
  PROJECT_ID &&
    DATASET_ID &&
    TABLE_ID &&
    !PROJECT_ID.includes('<') &&
    !DATASET_ID.includes('<') &&
    !TABLE_ID.includes('<'),
);

let chatClient = null;
if (HAS_BQ_CONFIG) {
  chatClient = new DataChatServiceClient();
}

const fmtBDT = (n) =>
  (Number(n) < 0 ? '-' : '') +
  '৳' +
  new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 }).format(
    Math.abs(Math.round(Number(n) || 0)),
  );

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function streamLocalAnalytics(res, message, history, snapshot) {
  const records = Array.isArray(snapshot?.records) ? snapshot.records : [];
  const monthly = Array.isArray(snapshot?.monthlyCashflow) ? snapshot.monthlyCashflow : [];
  const kpis = snapshot?.kpis || {};
  const q = message.toLowerCase();

  const thoughts = [
    'Parsing natural language intent against Takar Khata schema...',
    `Scanning ${records.length} ledger records and ${monthly.length} monthly cashflow buckets...`,
    'Aggregating category totals, net P&L, and pending receivables...',
  ];

  for (const t of thoughts) {
    res.write(`data: ${JSON.stringify({ type: 'THOUGHT', content: t })}\n\n`);
    await sleep(140);
  }

  let markdown = '';
  let suggestions = [];

  if (q.includes('cashflow') || q.includes('income') || q.includes('expense') || q.includes('আয়') || q.includes('ব্যয়')) {
    const totalIn = monthly.reduce((s, m) => s + m.income, 0);
    const totalOut = monthly.reduce((s, m) => s + m.expense, 0);
    const rows = monthly
      .map((m) => `| ${m.month} | ${fmtBDT(m.income)} | ${fmtBDT(m.expense)} | ${fmtBDT(m.income - m.expense)} |`)
      .join('\n');
    markdown = `### Monthly Cashflow Analysis (আয় বনাম ব্যয়)\n\nAcross the last **${monthly.length} months**, total income was **${fmtBDT(totalIn)}** and total expenses were **${fmtBDT(totalOut)}**, generating net savings of **${fmtBDT(totalIn - totalOut)}**.\n\n| Month | Income | Expense | Net Saved |\n| :--- | :--- | :--- | :--- |\n${rows}\n\n- Latest month net cashflow: **${fmtBDT(kpis.netCashflow || 0)}**`;
    suggestions = [
      'Which expense items are highest this month?',
      'Compare my savings rate against my investment portfolio',
      'Show pending receivables and payables',
    ];
  } else if (q.includes('receivable') || q.includes('payable') || q.includes('pending') || q.includes('পাওনা') || q.includes('দেনা')) {
    const rec = records.filter((r) => r.category === 'Receivables' || r.status === 'Pending');
    const bullets = rec
      .map((r) => `- **${r.name}** (\`${r.id}\`, *${r.status}*): **${fmtBDT(r.currentValue)}** — ${r.notes}`)
      .join('\n');
    markdown = `### Receivables & Pending Follow-Ups\n\nNet receivables balance stands at **${fmtBDT(kpis.receivables || 0)}** with **${rec.length}** open or pending entries:\n\n${bullets || '- No pending items found.'}`;
    suggestions = [
      'Summarize my total portfolio worth and top performing assets',
      'Analyze my monthly income vs expense cashflow',
      'What is my total crypto exposure?',
    ];
  } else if (q.includes('crypto') || q.includes('btc') || q.includes('eth') || q.includes('sol')) {
    const cryptos = records.filter((r) => r.category === 'Crypto');
    const cVal = cryptos.reduce((s, r) => s + r.currentValue, 0);
    const cPnl = cryptos.reduce((s, r) => s + r.pnl, 0);
    const rows = cryptos
      .map((c) => `| ${c.name} | ${c.venue} | ${fmtBDT(c.currentValue)} | ${c.pnl >= 0 ? '+' : ''}${fmtBDT(c.pnl)} |`)
      .join('\n');
    markdown = `### Crypto Holdings Breakdown\n\nTotal crypto value is **${fmtBDT(cVal)}** with net P&L of **${cPnl >= 0 ? '+' : ''}${fmtBDT(cPnl)}**.\n\n| Asset | Venue | Value | P&L |\n| :--- | :--- | :--- | :--- |\n${rows}`;
    suggestions = [
      'Which asset has the highest return overall?',
      'Analyze my monthly income vs expense cashflow',
      'Show my fixed income deposits (FDR & Sanchaypatra)',
    ];
  } else {
    const topAssets = [...records]
      .filter((r) => !['Daily Ledger', 'Receivables'].includes(r.category))
      .sort((a, b) => b.pnl - a.pnl)
      .slice(0, 4);
    const rows = topAssets
      .map((a) => `| ${a.name} | ${a.category} | ${fmtBDT(a.currentValue)} | ${a.pnl >= 0 ? '+' : ''}${fmtBDT(a.pnl)} |`)
      .join('\n');
    const turnNote = history?.length > 1 ? `\n\n> Follow-up context applied (${history.length} prior turns).` : '';
    markdown = `### Takar Khata Executive Summary\n\n- **Total Portfolio Worth:** ${fmtBDT(kpis.netWorth || 0)}\n- **Total Invested Capital:** ${fmtBDT(kpis.totalInvested || 0)}\n- **Total Profit / Loss:** ${kpis.totalPnl >= 0 ? '+' : ''}${fmtBDT(kpis.totalPnl || 0)} (${Number(kpis.pnlPct || 0).toFixed(1)}%)\n- **Monthly Net Cashflow:** ${fmtBDT(kpis.netCashflow || 0)}\n\n### Top Performing Assets\n\n| Asset | Category | Current Value | Net P&L |\n| :--- | :--- | :--- | :--- |\n${rows}${turnNote}`;
    suggestions = [
      'Analyze my monthly income vs expense cashflow',
      'What is my total crypto exposure?',
      'Which receivables or pending items need follow-up?',
    ];
  }

  const chunks = markdown.match(/.{1,48}(\s|$)/g) || [markdown];
  for (const part of chunks) {
    res.write(`data: ${JSON.stringify({ type: 'FINAL_RESPONSE', content: part })}\n\n`);
    await sleep(30);
  }

  for (const s of suggestions) {
    res.write(`data: ${JSON.stringify({ type: 'SUGGESTION', content: s })}\n\n`);
  }
}

app.get('/api/health', (_req, res) => {
  res.json({
    ok: true,
    mode: HAS_BQ_CONFIG ? 'bigquery' : 'local-sandbox',
    project: HAS_BQ_CONFIG ? PROJECT_ID : null,
  });
});

app.post('/api/ledger/sync', (req, res) => {
  const count = Array.isArray(req.body?.records) ? req.body.records.length : 0;
  res.json({ ok: true, syncedRecords: count, timestamp: new Date().toISOString() });
});

app.post('/api/chat', async (req, res) => {
  const { message, history, snapshot } = req.body || {};

  res.setHeader('Content-Type', 'text/event-stream');
  res.setHeader('Cache-Control', 'no-cache');
  res.setHeader('Connection', 'keep-alive');

  if (!message || typeof message !== 'string') {
    res.write(`data: ${JSON.stringify({ type: 'FINAL_RESPONSE', content: 'Please provide a question.' })}\n\n`);
    res.write('data: [DONE]\n\n');
    res.end();
    return;
  }

  if (!HAS_BQ_CONFIG || !chatClient) {
    try {
      await streamLocalAnalytics(res, message, history, snapshot);
    } catch (err) {
      res.write(
        `data: ${JSON.stringify({ type: 'FINAL_RESPONSE', content: `\n\n**Local Analytics Error**: ${err.message}` })}\n\n`,
      );
    } finally {
      res.write('data: [DONE]\n\n');
      res.end();
    }
    return;
  }

  const formattedHistory = [];
  if (Array.isArray(history)) {
    for (const msg of history) {
      if (msg.role === 'user') {
        formattedHistory.push({ userMessage: { text: msg.content } });
      } else if (msg.role === 'model') {
        formattedHistory.push({ systemMessage: { text: { parts: [msg.content] } } });
      }
    }
  }
  formattedHistory.push({ userMessage: { text: message } });

  try {
    const chatRequest = {
      parent: `projects/${PROJECT_ID}/locations/us`,
      messages: formattedHistory,
      inlineContext: {
        systemInstruction:
          'You are a financial and portfolio analytics assistant for Takar Khata. Write SQL against BigQuery to answer user questions accurately.',
        datasourceReferences: {
          bq: {
            tableReferences: [
              {
                projectId: PROJECT_ID,
                datasetId: DATASET_ID,
                tableId: TABLE_ID,
              },
            ],
          },
        },
        options: { chart: {} },
      },
    };

    const stream = chatClient.chat(chatRequest);

    stream.on('data', (response) => {
      const sysMsg = response.systemMessage;
      if (!sysMsg) return;

      if (sysMsg.suggestions && sysMsg.suggestions.length > 0) {
        for (const suggestion of sysMsg.suggestions) {
          res.write(
            `data: ${JSON.stringify({ type: 'SUGGESTION', content: suggestion.title })}\n\n`,
          );
        }
      }

      if (sysMsg.text && sysMsg.text.parts) {
        const typeValue = sysMsg.textType ?? sysMsg.text.textType;
        if (
          typeValue === 'TEXT_TYPE_UNSPECIFIED' ||
          typeValue === 'UNSPECIFIED' ||
          typeValue === 0
        ) {
          for (const suggestion of sysMsg.text.parts) {
            if (suggestion && suggestion.trim()) {
              res.write(
                `data: ${JSON.stringify({ type: 'SUGGESTION', content: suggestion.trim() })}\n\n`,
              );
            }
          }
        } else {
          const textContent = sysMsg.text.parts.join('\n');
          const evtType =
            typeValue === 'TEXT_TYPE_THOUGHT' || typeValue === 'THOUGHT' || typeValue === 1
              ? 'THOUGHT'
              : 'FINAL_RESPONSE';
          res.write(`data: ${JSON.stringify({ type: evtType, content: textContent })}\n\n`);
        }
      }
    });

    stream.on('end', () => {
      res.write('data: [DONE]\n\n');
      res.end();
    });

    stream.on('error', (err) => {
      console.error('Gemini API Error:', err);
      res.write(
        `data: ${JSON.stringify({ type: 'FINAL_RESPONSE', content: `\n\n**API Error**: ${err.message}` })}\n\n`,
      );
      res.write('data: [DONE]\n\n');
      res.end();
    });
  } catch (error) {
    console.error('Failure Setting Up Chat:', error);
    res.write(
      `data: ${JSON.stringify({ type: 'FINAL_RESPONSE', content: 'Connection failed.' })}\n\n`,
    );
    res.write('data: [DONE]\n\n');
    res.end();
  }
});

const PORT = process.env.PORT || 3001;
app.listen(PORT, () => {
  console.log(
    `Express chat API listening on http://localhost:${PORT} (mode: ${
      HAS_BQ_CONFIG ? 'bigquery' : 'local-sandbox'
    })`,
  );
});
