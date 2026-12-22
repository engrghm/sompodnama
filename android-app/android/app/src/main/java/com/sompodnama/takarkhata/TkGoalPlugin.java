package com.sompodnama.takarkhata;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.notification.StatusBarNotification;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.HashSet;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The page's side of the price watch that runs while the app is closed (TkGoalReceiver): it hands over the waiting
 * price alarms and targets of coins and stocks (sync), takes back what was reached while it was away (fired, then ack), and
 * wipes it all when the person signs out (clear). checkNow looks at the prices at once, for trying it out.
 */
@CapacitorPlugin(name = "TkGoal")
public class TkGoalPlugin extends Plugin {

    private static String text(JSONObject o, String key, int max) {
        String s = o.optString(key, "");
        if (s == null) return "";
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** how many dollars one unit of a price's money is (0: not known) */
    private static double rate(JSONObject o, String key) {
        double v = o.optDouble(key, 0);
        return v > 0 && !Double.isInfinite(v) ? v : 0;
    }

    @PluginMethod
    public void sync(PluginCall call) {
        Context ctx = getContext();
        JSArray in = call.getArray("items");
        boolean hide = Boolean.TRUE.equals(call.getBoolean("hide", false));
        int n;
        synchronized (TkGoalReceiver.LOCK) {
            SharedPreferences p = TkGoalReceiver.prefs(ctx);
            // one that rang while the page was away stays out until the page has taken it (fired, ack)
            JSONObject fired = TkGoalReceiver.fired(p);
            JSONArray keep = new JSONArray();
            HashSet<String> seen = new HashSet<>();
            if (in != null) {
                for (int k = 0; k < in.length() && keep.length() < TkGoalReceiver.MAX_ITEMS; k++) {
                    JSONObject o = in.optJSONObject(k);
                    if (o == null) continue;
                    String id = text(o, "id", 80), cg = text(o, "cg", 80), bs = text(o, "bs", 24), dir = text(o, "dir", 8);
                    String fb = text(o, "fb", 24), yh = text(o, "yh", 20), yc = text(o, "yc", 3);
                    double px = o.optDouble("px", 0), fk = rate(o, "fk"), yk = rate(o, "yk");
                    if (id.isEmpty() || fired.has(id) || !seen.add(id)) continue;
                    if (!(px > 0) || Double.isInfinite(px)) continue;
                    if (!cg.matches("[a-z0-9][a-z0-9.\\-]{0,79}")) cg = "";
                    // a stock has no coin id, but a symbol on Binance's futures market, on Yahoo Finance, or on both
                    if (!fb.matches(TkGoalReceiver.FUTURES) || !(fk > 0)) fb = "";
                    if (!yh.matches(TkGoalReceiver.YAHOO) || !yc.matches("[A-Za-z]{3}") || !(yk > 0)) yh = "";
                    if (cg.isEmpty() && fb.isEmpty() && yh.isEmpty()) continue;
                    if (!"above".equals(dir) && !"below".equals(dir)) continue;
                    try {
                        JSONObject it = new JSONObject();
                        it.put("id", id);
                        it.put("cg", cg);
                        it.put("bs", bs.matches("[A-Z0-9]{1,20}USDT") ? bs : "");
                        if (!fb.isEmpty()) {
                            it.put("fb", fb);
                            it.put("fk", fk);
                        }
                        if (!yh.isEmpty()) {
                            it.put("yh", yh);
                            it.put("yc", yc);
                            it.put("yk", yk);
                        }
                        it.put("dir", dir);
                        it.put("px", px);
                        it.put("sym", text(o, "sym", 20));
                        it.put("lbl", text(o, "lbl", 80));
                        it.put("n", text(o, "n", 300));
                        it.put("goal", o.optBoolean("goal", false));
                        keep.put(it);
                    } catch (Exception ignored) {
                        // a malformed alarm is left out
                    }
                }
            }
            p.edit().putString("items", keep.toString()).putBoolean("hide", hide).commit();
            n = keep.length();
        }
        TkGoalReceiver.arm(ctx, "keep");
        JSObject r = new JSObject();
        r.put("watching", n);
        call.resolve(r);
    }

    @PluginMethod
    public void fired(PluginCall call) {
        JSArray list = new JSArray();
        synchronized (TkGoalReceiver.LOCK) {
            JSONObject f = TkGoalReceiver.fired(TkGoalReceiver.prefs(getContext()));
            Iterator<String> keys = f.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                JSONObject v = f.optJSONObject(id);
                JSObject o = new JSObject();
                o.put("id", id);
                o.put("at", v != null ? v.optLong("at", 0L) : 0L);
                o.put("p", v != null ? v.optDouble("p", 0) : 0);
                list.put(o);
            }
        }
        JSObject r = new JSObject();
        r.put("list", list);
        call.resolve(r);
    }

    @PluginMethod
    public void ack(PluginCall call) {
        JSArray ids = call.getArray("ids");
        synchronized (TkGoalReceiver.LOCK) {
            SharedPreferences p = TkGoalReceiver.prefs(getContext());
            JSONObject f = TkGoalReceiver.fired(p);
            if (ids != null) for (int k = 0; k < ids.length(); k++) f.remove(ids.optString(k, ""));
            p.edit().putString("fired", f.toString()).commit();
        }
        call.resolve();
    }

    @PluginMethod
    public void clear(PluginCall call) {
        Context ctx = getContext();
        synchronized (TkGoalReceiver.LOCK) {
            TkGoalReceiver.prefs(ctx).edit().clear().commit();
        }
        TkGoalReceiver.arm(ctx, "keep");   // nothing left to watch: the waiting check is taken away
        // this account's price notifications leave the notification shade too
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                for (StatusBarNotification s : nm.getActiveNotifications()) {
                    if (s.getId() >= 100000000 && s.getId() < 190000000) nm.cancel(s.getTag(), s.getId());
                }
            } catch (RuntimeException ignored) {
                // nothing more to do
            }
        }
        call.resolve();
    }

    @PluginMethod
    public void checkNow(PluginCall call) {
        final Context ctx = getContext();
        new Thread(() -> {
            int hits = 0;
            try {
                hits = TkGoalReceiver.check(ctx);
            } catch (Throwable ignored) {
                hits = -1;
            }
            try {
                TkGoalReceiver.arm(ctx, "keep");
            } catch (Throwable ignored) {
                // the next sync sets it
            }
            JSObject r = new JSObject();
            r.put("hits", hits);
            call.resolve(r);
        }, "tk-goal-now").start();
    }
}
