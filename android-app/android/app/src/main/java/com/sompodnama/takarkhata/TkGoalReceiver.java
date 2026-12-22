package com.sompodnama.takarkhata;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Keeps an eye on coin and stock prices while the app is closed, for the page's waiting price alarms and targets (লক্ষ্য).
 * The page hands over the list (TkGoalPlugin.sync); about every 15 minutes Android wakes this receiver, which asks
 * CoinGecko for the coins (Binance for any it did not answer) and Binance futures for the stocks (Yahoo Finance for the
 * rest), shows a phone notification with the note for each alarm that was reached, and keeps those for the page, which
 * marks them as rung the next time the app opens. The targets on the home screen (TkWidgets) follow the same prices.
 * Nothing is sent anywhere: only coin ids and stock symbols go out, to the public price services the page already uses.
 * The checks are inexact (no exact-alarm permission); Android may delay them while the phone sleeps or saves battery.
 */
public class TkGoalReceiver extends BroadcastReceiver {

    static final String PREFS = "tk_goal";
    static final String ACTION_CHECK = "com.sompodnama.takarkhata.GOAL_CHECK";
    static final String CHANNEL = "tk_goal";
    static final long EVERY = 15 * 60 * 1000L;
    static final int MAX_ITEMS = 60;
    /** a symbol on Binance's futures market, and one on Yahoo Finance: anything else is never asked for */
    static final String FUTURES = "[A-Z0-9]{1,20}(USDT|USDC)";
    static final String YAHOO = "[A-Z0-9.\\-=^&]{1,20}";
    /** items and fired are read and written by the page's calls and by a check: one at a time */
    static final Object LOCK = new Object();
    private static final int REQ_CHECK = 21;
    private static final int REQ_OPEN = 22;
    private static final int MAX_FIRED = 100;

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static JSONArray items(SharedPreferences p) {
        try {
            return new JSONArray(p.getString("items", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** id -> {at, p}: what was reached while the page was not there to see it */
    static JSONObject fired(SharedPreferences p) {
        try {
            return new JSONObject(p.getString("fired", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context ctx = context.getApplicationContext();
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_CHECK.equals(action)) {
            // the next check is set first, so a check cut short (no internet, the phone ending the app) does not end the chain
            try {
                arm(ctx, "next");
            } catch (Throwable ignored) {
                // the next sync from the page sets it
            }
            final PendingResult done = goAsync();
            new Thread(() -> {
                try {
                    check(ctx);
                } catch (Throwable ignored) {
                    // a failed check waits for the next one
                } finally {
                    try {
                        arm(ctx, "keep");   // with every alarm reached, nothing is left to watch: the waiting check goes
                    } catch (Throwable ignored) {
                        // nothing more can be done here
                    }
                    done.finish();
                }
            }, "tk-goal-check").start();
            return;
        }
        // the phone restarted or the app was updated: the waiting check may be gone, so it is set again
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        try {
            arm(ctx, "keep");
        } catch (Throwable ignored) {
            // the next sync from the page sets it
        }
    }

    private static PendingIntent checkIntent(Context ctx, int extraFlags) {
        Intent i = new Intent(ctx, TkGoalReceiver.class).setAction(ACTION_CHECK);
        return PendingIntent.getBroadcast(ctx, REQ_CHECK, i, extraFlags | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Sets the next check. mode "keep": leave a check that is already waiting; "next": in 15 minutes; "soon": in a
     * few seconds (the page's "check now", for trying it out). With nothing to watch, the waiting check is taken away.
     */
    static void arm(Context ctx, String mode) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        SharedPreferences p = prefs(ctx);
        int n;
        synchronized (LOCK) {
            n = items(p).length();
        }
        if (n == 0) {
            PendingIntent old = checkIntent(ctx, PendingIntent.FLAG_NO_CREATE);
            if (old != null) {
                am.cancel(old);
                old.cancel();
            }
            p.edit().remove("next").apply();
            return;
        }
        long now = System.currentTimeMillis();
        long next = p.getLong("next", 0L);
        if ("keep".equals(mode) && next > now && next - now <= EVERY + 60000L && checkIntent(ctx, PendingIntent.FLAG_NO_CREATE) != null) return;
        long at = "soon".equals(mode) ? now + 3000L : now + EVERY;
        PendingIntent pi = checkIntent(ctx, PendingIntent.FLAG_UPDATE_CURRENT);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        p.edit().putLong("next", at).apply();
    }

    /** one look at the prices; returns how many alarms were reached */
    static int check(Context ctx) {
        JSONArray list;
        boolean hide;
        synchronized (LOCK) {
            SharedPreferences p = prefs(ctx);
            list = items(p);
            hide = p.getBoolean("hide", false);
        }
        int n = list.length();
        if (n == 0) return 0;
        long started = System.currentTimeMillis();
        Stocks stocks = new Stocks(list);   // asked at the same time as the coins below
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (int k = 0; k < n; k++) {
            JSONObject it = list.optJSONObject(k);
            if (it == null) continue;
            String cg = it.optString("cg", "");
            if (cg.matches("[a-z0-9][a-z0-9.\\-]{0,79}")) ids.add(cg);
        }
        HashMap<String, Double> byCg = new HashMap<>();
        if (!ids.isEmpty()) {
            try {
                StringBuilder q = new StringBuilder();
                for (String id : ids) {
                    if (q.length() > 0) q.append(',');
                    q.append(id);
                }
                // a sleeping phone gives the app about 10 seconds of internet after the check wakes it
                JSONObject r = new JSONObject(get("https://api.coingecko.com/api/v3/simple/price?ids=" + q + "&vs_currencies=usd", 6000));
                for (String id : ids) {
                    JSONObject o = r.optJSONObject(id);
                    double v = o != null ? o.optDouble("usd", Double.NaN) : Double.NaN;
                    if (v > 0) byCg.put(id, v);
                }
            } catch (Throwable ignored) {
                // CoinGecko busy or no internet: Binance below
            }
        }
        HashMap<String, Double> byBs = new HashMap<>();
        int asked = 0;
        for (int k = 0; k < n; k++) {
            JSONObject it = list.optJSONObject(k);
            if (it == null || byCg.containsKey(it.optString("cg", ""))) continue;
            String bs = it.optString("bs", "");
            if (!bs.matches("[A-Z0-9]{1,20}USDT") || byBs.containsKey(bs)) continue;
            if (asked >= 12 || System.currentTimeMillis() - started > 20000L) break;
            asked++;
            double v = 0;
            try {
                JSONObject r = new JSONObject(get("https://api.binance.com/api/v3/ticker/price?symbol=" + bs, 4000));
                v = Double.parseDouble(r.optString("price", "0"));
            } catch (Throwable ignored) {
                v = 0;
            }
            byBs.put(bs, v);
        }
        stocks.await(Math.max(1500L, started + 12000L - System.currentTimeMillis()));
        long now = System.currentTimeMillis();
        List<JSONObject> hits = new ArrayList<>();
        HashSet<String> hitIds = new HashSet<>();
        HashMap<String, Double> saw = new HashMap<>();
        for (int k = 0; k < n; k++) {
            JSONObject it = list.optJSONObject(k);
            if (it == null) continue;
            Double got = byCg.get(it.optString("cg", ""));
            if (got == null) got = byBs.get(it.optString("bs", ""));
            if (got == null) got = stocks.price(it);
            double price = got != null ? got : 0;
            double px = it.optDouble("px", 0);
            if (!(price > 0) || !(px > 0)) continue;
            saw.put(it.optString("id", ""), price);
            boolean below = "below".equals(it.optString("dir", "above"));
            if (below ? price > px : price < px) continue;
            String id = it.optString("id", "");
            if (id.isEmpty() || !hitIds.add(id)) continue;
            try {
                JSONObject h = new JSONObject();
                h.put("id", id);
                h.put("at", now);
                h.put("p", price);
                hits.add(h);
            } catch (Exception ignored) {
                continue;
            }
            notifyHit(ctx, it, price, hide);
        }
        try {
            if (TkBoard.saveGoals(ctx, saw)) TkWidgets.paint(ctx, new HashSet<>(Collections.singleton("goal")));
        } catch (Throwable ignored) {
            // the widget keeps what it showed
        }
        if (hits.isEmpty()) return 0;
        synchronized (LOCK) {
            SharedPreferences p = prefs(ctx);
            JSONArray cur = items(p), keep = new JSONArray();
            for (int k = 0; k < cur.length(); k++) {
                JSONObject it = cur.optJSONObject(k);
                if (it != null && !hitIds.contains(it.optString("id", ""))) keep.put(it);
            }
            JSONObject f = fired(p);
            for (JSONObject h : hits) {
                try {
                    JSONObject v = new JSONObject();
                    v.put("at", h.optLong("at"));
                    v.put("p", h.optDouble("p"));
                    f.put(h.optString("id"), v);
                } catch (Exception ignored) {
                    // kept as far as it goes
                }
            }
            // a page that never opens again does not let the list grow without end
            while (f.length() > MAX_FIRED) {
                String oldest = null;
                long when = Long.MAX_VALUE;
                Iterator<String> keys = f.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject v = f.optJSONObject(key);
                    long at = v != null ? v.optLong("at", 0L) : 0L;
                    if (at < when) {
                        when = at;
                        oldest = key;
                    }
                }
                if (oldest == null) break;
                f.remove(oldest);
            }
            p.edit().putString("items", keep.toString()).putString("fired", f.toString()).commit();
        }
        return hits.size();
    }

    /**
     * The dollar prices of the stocks (TradFi) on the list, asked four at a time: Binance's futures price first, then
     * Yahoo's, if its answer is in the money the page expected. fk and yk turn one unit of that money into dollars.
     */
    private static final class Stocks {

        private static final int MAX = 24;
        private final ConcurrentHashMap<String, Double> got = new ConcurrentHashMap<>();
        private final ExecutorService pool;

        Stocks(JSONArray list) {
            LinkedHashMap<String, JSONObject> ask = new LinkedHashMap<>();
            for (int k = 0; k < list.length(); k++) {
                JSONObject it = list.optJSONObject(k);
                String key = it != null ? key(it) : "";
                if (!key.isEmpty() && !ask.containsKey(key)) ask.put(key, it);
            }
            if (ask.isEmpty()) {
                pool = null;
                return;
            }
            List<String> keys = new ArrayList<>(ask.keySet());
            pool = Executors.newFixedThreadPool(Math.min(4, keys.size()));
            // a longer list is looked at in turns, so that each one has its look within a few checks
            int from = keys.size() > MAX ? (int) (System.currentTimeMillis() / EVERY * MAX % keys.size()) : 0;
            for (int k = 0; k < Math.min(MAX, keys.size()); k++) {
                final String key = keys.get((from + k) % keys.size());
                final JSONObject it = ask.get(key);
                pool.execute(() -> {
                    double v = 0;
                    try {
                        v = futures(it.optString("fb", "")) * it.optDouble("fk", 0);
                    } catch (Throwable ignored) {
                        // Yahoo below
                    }
                    try {
                        if (!(v > 0)) v = yahoo(it.optString("yh", ""), it.optString("yc", "")) * it.optDouble("yk", 0);
                    } catch (Throwable ignored) {
                        // no answer now: the next check asks again
                    }
                    if (v > 0 && !Double.isInfinite(v)) got.put(key, v);
                });
            }
            pool.shutdown();
        }

        private static String key(JSONObject it) {
            String fb = it.optString("fb", ""), yh = it.optString("yh", "");
            return fb.isEmpty() && yh.isEmpty() ? "" : fb + "|" + yh;
        }

        /** until each one has answered, but no longer than this: a late one waits for the next check */
        void await(long ms) {
            if (pool == null) return;
            try {
                if (!pool.awaitTermination(ms, TimeUnit.MILLISECONDS)) pool.shutdownNow();
            } catch (InterruptedException e) {
                pool.shutdownNow();
            }
        }

        Double price(JSONObject it) {
            return got.get(key(it));
        }

        private static double futures(String fb) throws Exception {
            if (!fb.matches(FUTURES)) return 0;
            return Double.parseDouble(new JSONObject(get("https://fapi.binance.com/fapi/v1/ticker/price?symbol=" + fb, 4000)).optString("price", "0"));
        }

        private static double yahoo(String yh, String yc) throws Exception {
            if (!yh.matches(YAHOO)) return 0;
            JSONObject meta = new JSONObject(get("https://query1.finance.yahoo.com/v8/finance/chart/" + URLEncoder.encode(yh, "UTF-8") + "?range=1d&interval=1d", 4000))
                .getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta");
            return yc.equals(meta.optString("currency", "")) ? meta.optDouble("regularMarketPrice", 0) : 0;
        }
    }

    /** one answer from a price service, as text (the widgets ask through this too) */
    static String get(String url, int timeoutMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("Accept", "application/json");
            if (url.startsWith("https://query1.finance.yahoo.com/")) c.setRequestProperty("User-Agent", "Mozilla/5.0");   // the same name the page gives it
            c.setUseCaches(false);
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("http " + code);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) != -1) {
                    out.write(buf, 0, r);
                    if (out.size() > 512 * 1024) throw new Exception("too long");
                }
                return out.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }

    /** a notification id of its own for each alarm, away from the ids the reminders and loans use */
    static int nid(String id) {
        return 100000000 + ((id.hashCode() & 0x7fffffff) % 90000000);
    }

    /** a dollar price with Bangla digits, as the page writes it */
    static String bnNum(double v) {
        double a = Math.abs(v);
        int d = a >= 1 ? 2 : Math.min(10, (int) Math.ceil(-Math.log10(a)) + 3);
        DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        f.setMinimumFractionDigits(a >= 1 ? 2 : 0);
        f.setMaximumFractionDigits(d);
        String s = f.format(a);
        StringBuilder b = new StringBuilder(v < 0 ? "-" : "");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('\u09E6' + (c - '0')) : c);
        }
        return b.toString();
    }

    private static int icon(Context ctx) {
        return R.drawable.ic_stat_tk;   // the same small white mark the reminders use
    }

    private static void notifyHit(Context ctx, JSONObject it, double price, boolean hide) {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {   // made once; after that the call only refreshes the name and these words
            NotificationChannel ch = new NotificationChannel(CHANNEL, "লক্ষ্য ও দামের অ্যালার্ম", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("কয়েন বা স্টকের দাম লক্ষ্যে পৌঁছালে, অ্যাপ বন্ধ থাকলেও");
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
        boolean goal = it.optBoolean("goal", false);
        String sym = it.optString("sym", "");
        String title;
        String body;
        String note = "";
        if (hide) {
            // the PIN lock is on: no coin, stock, amount or note where anyone could read it
            title = goal ? "একটা লক্ষ্যে পৌঁছেছে" : "একটা দামের অ্যালার্ম বেজেছে";
            body = "টাকার বই খুলে দেখুন";
        } else {
            title = goal ? "🎯 " + sym + " লক্ষ্যে পৌঁছেছে" : sym + " দামের অ্যালার্ম বেজেছে";
            body = "এখন $" + bnNum(price) + " · লক্ষ্য: " + it.optString("lbl", "");
            note = it.optString("n", "").trim();
        }
        NotificationCompat.Builder pub = new NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(icon(ctx))
            .setColor(0xFF0B7D5B)
            .setContentTitle("টাকার বই")
            .setContentText(goal ? "একটা লক্ষ্যে পৌঁছেছে" : "একটা দামের অ্যালার্ম বেজেছে");
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(icon(ctx))
            .setColor(0xFF0B7D5B)
            .setContentTitle(title)
            .setContentText(note.isEmpty() ? body : note)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(note.isEmpty() ? body : body + "\nআপনার নোট: " + note))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(pub.build())
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true);
        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (open != null) {
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            b.setContentIntent(PendingIntent.getActivity(ctx, REQ_OPEN, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        try {
            nm.notify(nid(it.optString("id", "")), b.build());
        } catch (RuntimeException ignored) {
            // notifications turned off for the app
        }
    }
}
