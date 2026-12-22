package com.sompodnama.takarkhata;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Fetches coin and stock prices for the home screen widgets (TkWidgets) while the app is closed: about every half hour,
 * and when the refresh button on a widget is tapped. It asks the same public price services as the page (CoinGecko, Binance,
 * Yahoo Finance) and sends them nothing but coin ids and stock symbols. A price the person typed by hand is never replaced.
 * The half-hour check does not wake a sleeping phone, and runs only while a widget that shows prices is on the home screen.
 */
public class TkWidgetPrices extends BroadcastReceiver {

    private static final String ACTION_CHECK = "com.sompodnama.takarkhata.WIDGET_PRICES";
    private static final String ACTION_TAP = "com.sompodnama.takarkhata.WIDGET_REFRESH";
    private static final int REQ_CHECK = 31;
    private static final int REQ_TAP = 32;
    /** the phone ends a receiver that takes too long: everything is asked within this time */
    private static final long MOST = 8500L;
    private static final int MAX_STOCKS = 24;
    private static volatile boolean running;

    /** what the refresh button on a widget does */
    static PendingIntent tap(Context ctx) {
        Intent i = new Intent(ctx, TkWidgetPrices.class).setAction(ACTION_TAP);
        return PendingIntent.getBroadcast(ctx, REQ_TAP, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent check(Context ctx, int flag) {
        Intent i = new Intent(ctx, TkWidgetPrices.class).setAction(ACTION_CHECK);
        return PendingIntent.getBroadcast(ctx, REQ_CHECK, i, flag | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Starts the half-hour checks when a widget shows prices, and stops them when none does. */
    static void arm(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent old = check(ctx, PendingIntent.FLAG_NO_CREATE);
        if (!TkWidgets.placed(ctx, true)) {
            if (old != null) {
                am.cancel(old);
                old.cancel();
            }
            return;
        }
        if (old != null) return;   // already running
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_HALF_HOUR, AlarmManager.INTERVAL_HALF_HOUR, check(ctx, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        final boolean tapped = ACTION_TAP.equals(action);
        if (!tapped && !ACTION_CHECK.equals(action)) return;
        final Context ctx = context.getApplicationContext();
        if (running) return;   // the answer that is on its way serves this one too
        running = true;
        final PendingResult done = goAsync();
        new Thread(() -> {
            try {
                if (tapped) {
                    TkBoard.setFetching(ctx, "busy");
                    paint(ctx);
                }
                boolean ok = fetch(ctx);
                // a check nobody asked for says nothing when it fails; the time beside the prices shows how old they are
                if (ok || tapped) TkBoard.setFetching(ctx, ok ? "" : "fail");
                if (ok || tapped) paint(ctx);
                arm(ctx);
            } catch (Throwable ignored) {
                // the next check asks again
            } finally {
                running = false;
                done.finish();
            }
        }, "tk-widget-prices").start();
    }

    private static void paint(Context ctx) {
        TkWidgets.paint(ctx, new HashSet<>(Arrays.asList("coin", "tf")));
    }

    /** Asks for every live price on the widgets and keeps the answers; false when none came. */
    static boolean fetch(Context ctx) throws Exception {
        final long end = System.currentTimeMillis() + MOST;
        TkBoard b = new TkBoard(ctx);
        final Map<String, double[]> got = new ConcurrentHashMap<>();
        LinkedHashMap<String, JSONObject> coins = live(b, "coin"), stocks = live(b, "tf");
        if (coins.isEmpty() && stocks.isEmpty()) return true;
        ExecutorService pool = Executors.newFixedThreadPool(4);
        if (!coins.isEmpty()) pool.execute(() -> coins(coins, got, end));
        int n = 0;
        for (Map.Entry<String, JSONObject> e : stocks.entrySet()) {
            if (++n > MAX_STOCKS) break;
            final String sym = e.getKey();
            final JSONObject r = e.getValue();
            pool.execute(() -> {
                double[] p = stock(r, end);
                if (good(p)) got.put("tf:" + sym, p);
            });
        }
        pool.shutdown();
        try {
            if (!pool.awaitTermination(Math.max(500L, end - System.currentTimeMillis()), TimeUnit.MILLISECONDS)) pool.shutdownNow();
        } catch (InterruptedException e) {
            pool.shutdownNow();
        }
        if (got.isEmpty()) return false;
        JSONObject was = b.prices(), all = new JSONObject();
        // one that did not answer now keeps its last price, unless the page has sent a newer one since
        JSONObject old = was.optJSONObject("p");
        long at = was.optLong("at", 0L);
        for (Iterator<String> it = old == null ? null : old.keys(); it != null && it.hasNext(); ) {
            String k = it.next();
            JSONObject part = b.part(k.startsWith("tf:") ? "tf" : "coin");
            boolean listed = k.startsWith("tf:") ? stocks.containsKey(k.substring(3)) : k.startsWith("coin:") && coins.containsKey(k.substring(5));
            if (listed && part != null && at > part.optLong("at", 0L)) all.put(k, old.opt(k));
        }
        for (Map.Entry<String, double[]> e : got.entrySet()) {
            JSONArray a = new JSONArray();
            a.put(e.getValue()[0]);
            if (!Double.isNaN(e.getValue()[1])) a.put(e.getValue()[1]);
            all.put(e.getKey(), a);
        }
        JSONObject px = new JSONObject();
        px.put("at", System.currentTimeMillis());
        px.put("p", all);
        TkBoard.savePrices(ctx, px);
        return true;
    }

    private static boolean good(double[] p) {
        return p != null && p[0] > 0 && !Double.isInfinite(p[0]);
    }

    /** the holdings whose price comes from the market, by symbol */
    private static LinkedHashMap<String, JSONObject> live(TkBoard b, String part) {
        LinkedHashMap<String, JSONObject> out = new LinkedHashMap<>();
        for (JSONObject r : TkBoard.rows(b.part(part), "rows")) if (r.optInt("l", 0) == 1) out.put(r.optString("s", ""), r);
        return out;
    }

    /** CoinGecko for all of them at once; Binance, one at a time, for those it did not answer */
    private static void coins(LinkedHashMap<String, JSONObject> coins, Map<String, double[]> got, long end) {
        StringBuilder q = new StringBuilder();
        for (JSONObject r : coins.values()) {
            String cg = r.optString("cg", "");
            if (!cg.matches("[a-z0-9][a-z0-9.\\-]{0,79}")) continue;
            if (q.length() > 0) q.append(',');
            q.append(cg);
        }
        if (q.length() > 0) {
            try {
                JSONObject a = new JSONObject(TkGoalReceiver.get("https://api.coingecko.com/api/v3/simple/price?ids=" + q + "&vs_currencies=usd&include_24hr_change=true", 5000));
                for (Map.Entry<String, JSONObject> e : coins.entrySet()) {
                    JSONObject o = a.optJSONObject(e.getValue().optString("cg", ""));
                    double[] p = o == null ? null : new double[] { o.optDouble("usd", 0), o.optDouble("usd_24h_change", Double.NaN) };
                    if (good(p)) got.put("coin:" + e.getKey(), p);
                }
            } catch (Exception ignored) {
                // busy, or no internet: Binance below
            }
        }
        int asked = 0;
        for (Map.Entry<String, JSONObject> e : coins.entrySet()) {
            String bs = e.getValue().optString("bs", "");
            if (got.containsKey("coin:" + e.getKey()) || !bs.matches("[A-Z0-9]{1,20}USDT")) continue;
            long left = end - System.currentTimeMillis();
            if (++asked > 12 || left < 600L) return;
            try {
                JSONObject a = new JSONObject(TkGoalReceiver.get("https://api.binance.com/api/v3/ticker/24hr?symbol=" + bs, (int) Math.min(3000L, left)));
                double[] p = { a.optDouble("lastPrice", 0), a.optDouble("priceChangePercent", Double.NaN) };
                if (good(p)) got.put("coin:" + e.getKey(), p);
            } catch (Exception ignored) {
                // not on Binance either: the last known price stays
            }
        }
    }

    /** a stock's dollar price and its change today: Binance's futures market first, then Yahoo Finance */
    private static double[] stock(JSONObject r, long end) {
        String fb = r.optString("fb", ""), yh = r.optString("yh", "");
        long left = end - System.currentTimeMillis();
        if (left < 600L) return null;
        if (fb.matches(TkGoalReceiver.FUTURES)) {
            try {
                JSONObject a = new JSONObject(TkGoalReceiver.get("https://fapi.binance.com/fapi/v1/ticker/24hr?symbol=" + fb, (int) Math.min(4000L, left)));
                double[] p = { a.optDouble("lastPrice", 0) * r.optDouble("fk", 0), a.optDouble("priceChangePercent", Double.NaN) };
                if (good(p)) return p;
            } catch (Exception ignored) {
                // Yahoo below
            }
        }
        left = end - System.currentTimeMillis();
        if (left < 600L || !yh.matches(TkGoalReceiver.YAHOO)) return null;
        try {
            JSONObject m = new JSONObject(TkGoalReceiver.get("https://query1.finance.yahoo.com/v8/finance/chart/" + URLEncoder.encode(yh, "UTF-8") + "?range=1d&interval=1d", (int) Math.min(4000L, left)))
                .getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta");
            if (!r.optString("yc", "").equals(m.optString("currency", ""))) return null;
            double now = m.optDouble("regularMarketPrice", 0), was = m.optDouble("chartPreviousClose", m.optDouble("previousClose", 0));
            return new double[] { now * r.optDouble("yk", 0), was > 0 ? (now - was) / was * 100 : Double.NaN };
        } catch (Exception e) {
            return null;
        }
    }
}
