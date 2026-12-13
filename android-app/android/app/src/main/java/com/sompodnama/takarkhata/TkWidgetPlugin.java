package com.sompodnama.takarkhata;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * The page's side of the home screen widget: it hands over this month's figures (update), wipes them when
 * the person signs out (clear), asks how many widgets are on the home screen (info), asks the home screen
 * to add one (pin), and hears which widget button was tapped (the "widget" event).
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
        JSObject r = new JSObject();
        r.put("widgets", TkWidgetProvider.ids(ctx).length);
        call.resolve(r);
    }

    @PluginMethod
    public void clear(PluginCall call) {
        Context ctx = getContext();
        TkWidgetProvider.prefs(ctx).edit().clear().apply();
        TkWidgetProvider.refresh(ctx);
        call.resolve();
    }

    @PluginMethod
    public void info(PluginCall call) {
        Context ctx = getContext();
        JSObject r = new JSObject();
        r.put("widgets", TkWidgetProvider.ids(ctx).length);
        r.put("canPin", canPin(ctx));
        call.resolve(r);
    }

    @PluginMethod
    public void pin(PluginCall call) {
        Context ctx = getContext();
        boolean asked = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && canPin(ctx)) {
            try {
                asked = AppWidgetManager.getInstance(ctx).requestPinAppWidget(new ComponentName(ctx, TkWidgetProvider.class), null, null);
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
     * A tap on the widget's "+ আয়" or "− ব্যয়" opens the app with that kind. The page hears it once: the kind is
     * taken off the intent, and an app reopened from Recents (with its old intent) does not act on it again.
     * Kept until the page listens, for a tap that started the app.
     */
    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (intent == null) return;
        String kind = intent.getStringExtra(TkWidgetProvider.EXTRA_ADD);
        if (kind == null) return;
        intent.removeExtra(TkWidgetProvider.EXTRA_ADD);
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        if (!"in".equals(kind) && !"out".equals(kind)) return;
        JSObject d = new JSObject();
        d.put("kind", kind);
        notifyListeners("widget", d, true);
    }
}
