package com.sompodnama.takarkhata;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Base64;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * The page's side of the home screen widgets: it hands over this month's figures for the first widget (update) and the
 * parts the other widgets draw (board), wipes them when the person signs out (clear), asks how many widgets of each
 * kind are on the home screen (info), shows what one looks like (picture), asks the home screen to add one (pin), and hears
 * what was tapped (the "widget" event).
 */
@CapacitorPlugin(name = "TkWidget")
public class TkWidgetPlugin extends Plugin {

    private static String text(PluginCall call, String key) {
        String s = call.getString(key, "");
        if (s == null) return "";
        return s.length() > 60 ? s.substring(0, 60) : s;
    }

    @PluginMethod
    public void update(PluginCall call) {
        Context ctx = getContext();
        SharedPreferences.Editor e = TkWidgetProvider.prefs(ctx).edit().clear();
        e.putBoolean("has", true);
        for (String k : new String[] { "ym", "month", "book", "in", "out", "net", "inLabel", "outLabel", "day", "dayOut", "why" }) {
            String s = text(call, k);
            if (!s.isEmpty()) e.putString(k, s);
        }
        e.putBoolean("neg", Boolean.TRUE.equals(call.getBoolean("neg", false)));
        e.putBoolean("hide", Boolean.TRUE.equals(call.getBoolean("hide", false)));
        e.apply();
        TkWidgetProvider.refresh(ctx);
        call.resolve(placed(ctx));
    }

    /**
     * Keeps the parts of the figures the page sent (parts: {days: {...}, coin: null, ...}; null takes one away) and draws
     * the widgets that show them. hide "pin" or "privacy": every part is wiped, and the widgets only say why.
     */
    @PluginMethod
    public void board(PluginCall call) {
        Context ctx = getContext();
        TkWidgets.paint(ctx, TkBoard.save(ctx, call.getObject("parts", null), text(call, "hide")));
        TkWidgets.timers(ctx);
        call.resolve(placed(ctx));
    }

    /** how many widgets there are: {widgets: all of them, kinds: {month: 1, today: 2}} */
    private static JSObject placed(Context ctx) {
        JSObject kinds = new JSObject();
        int all = TkWidgetProvider.ids(ctx).length;
        kinds.put("month", all);
        for (TkWidgets.Kind k : TkWidgets.KINDS) {
            int n = TkWidgets.ids(ctx, k.cls).length;
            kinds.put(k.name, n);
            all += n;
        }
        JSObject r = new JSObject();
        r.put("widgets", all);
        r.put("kinds", kinds);
        return r;
    }

    @PluginMethod
    public void clear(PluginCall call) {
        Context ctx = getContext();
        TkWidgetProvider.prefs(ctx).edit().clear().apply();
        TkBoard.prefs(ctx).edit().clear().apply();
        TkWidgetProvider.refresh(ctx);
        TkWidgets.paint(ctx, null);
        TkWidgets.timers(ctx);
        call.resolve();
    }

    @PluginMethod
    public void info(PluginCall call) {
        Context ctx = getContext();
        JSObject r = placed(ctx);
        r.put("canPin", canPin(ctx));
        call.resolve(r);
    }

    /** the picture of a kind of widget that the phone's own list of widgets shows (light or dark, as the phone is) */
    @PluginMethod
    public void picture(PluginCall call) {
        Context ctx = getContext();
        String kind = text(call, "kind");
        JSObject r = new JSObject();
        if ("month".equals(kind) || TkWidgets.kind(kind) != null) {
            int id = ctx.getResources().getIdentifier("tk_wp_" + kind, "drawable", ctx.getPackageName());
            if (id != 0) {
                try (InputStream in = ctx.getResources().openRawResource(id); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    r.put("src", "data:image/webp;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP));
                } catch (Exception ignored) {
                    // the page shows an icon in its place
                }
            }
        }
        call.resolve(r);
    }

    /** kind: the name of one of TkWidgets' kinds; without it (or "month"), the first widget */
    @PluginMethod
    public void pin(PluginCall call) {
        Context ctx = getContext();
        TkWidgets.Kind kind = TkWidgets.kind(text(call, "kind"));
        boolean asked = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && canPin(ctx)) {
            try {
                asked = AppWidgetManager.getInstance(ctx).requestPinAppWidget(new ComponentName(ctx, kind == null ? TkWidgetProvider.class : kind.cls), null, null);
            } catch (RuntimeException ignored) {
                asked = false;
            }
        }
        JSObject r = new JSObject();
        r.put("asked", asked);
        call.resolve(r);
    }

    private static boolean canPin(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        try {
            return AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * A tap on a widget opens the app with a name: a form to open ("in", "out", "coin"…) or a page ("p-budget"…), see
     * TkWidgets.GO. The page hears it once: the name is taken off the intent, and an app reopened from Recents (with its
     * old intent) does not act on it again. Kept until the page listens, for a tap that started the app.
     */
    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (intent == null) return;
        String kind = intent.getStringExtra(TkWidgetProvider.EXTRA_ADD);
        if (kind == null) return;
        intent.removeExtra(TkWidgetProvider.EXTRA_ADD);
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        if (!TkWidgets.known(kind)) return;
        JSObject d = new JSObject();
        d.put("kind", kind);
        notifyListeners("widget", d, true);
    }
}
