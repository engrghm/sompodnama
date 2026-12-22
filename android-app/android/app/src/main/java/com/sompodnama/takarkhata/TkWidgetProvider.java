package com.sompodnama.takarkhata;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The first home screen widget: this month's income, expense and what is left, with one-tap buttons that open the
 * app's income or expense form. The page works the figures out (the same ones its home screen shows) and hands
 * them over through TkWidgetPlugin; the widget only draws what it was given, and keeps no figures of its own.
 * The other widgets are in TkWidgets; the redraw just after midnight, kept here, is for all of them.
 */
public class TkWidgetProvider extends AppWidgetProvider {

    static final String PREFS = "tk_widget";
    static final String EXTRA_ADD = "tk_widget_add";
    private static final String ACTION_TICK = "com.sompodnama.takarkhata.WIDGET_TICK";

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int[] ids(Context ctx) {
        try {
            return AppWidgetManager.getInstance(ctx).getAppWidgetIds(new ComponentName(ctx, TkWidgetProvider.class));
        } catch (RuntimeException e) {
            return new int[0];
        }
    }

    /** Draws every one of these widgets again, e.g. after the page sent new figures. */
    static void refresh(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        for (int id : ids(ctx)) draw(ctx, m, id);
        midnight(ctx);
    }

    /** The redraw after midnight waits only while a widget, this one or any of TkWidgets, is on the home screen. */
    static void midnight(Context ctx) {
        if (ids(ctx).length > 0 || TkWidgets.placed(ctx, false)) nextDay(ctx);
        else stopNextDay(ctx);
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] appWidgetIds) {
        for (int id : appWidgetIds) draw(ctx, m, id);
        nextDay(ctx);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle newOptions) {
        draw(ctx, m, id);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (intent == null || !ACTION_TICK.equals(intent.getAction())) return;
        refresh(ctx);
        TkWidgets.paint(ctx, null);
    }

    @Override
    public void onDisabled(Context ctx) {
        midnight(ctx);
    }

    // three looks, by the room the home screen gives (in dp): one row with the balance and + / − (SMALL);
    // the three figures and the buttons (MEDIUM, about 100dp tall); the same with the name and month on top (FULL, about 135dp)
    private static final int SMALL = 0, MEDIUM = 1, FULL = 2;

    private static void draw(Context ctx, AppWidgetManager m, int id) {
        RemoteViews v;
        if (Build.VERSION.SDK_INT >= 31) {
            // the home screen picks the largest look that fits, and redraws by itself when the widget is resized
            Map<SizeF, RemoteViews> bySize = new HashMap<>();
            bySize.put(new SizeF(100f, 40f), build(ctx, SMALL));
            bySize.put(new SizeF(200f, 100f), build(ctx, MEDIUM));
            bySize.put(new SizeF(200f, 135f), build(ctx, FULL));
            v = new RemoteViews(bySize);
        } else {
            Bundle o = m.getAppWidgetOptions(id);
            int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            int look = (w > 0 && w < 200) || (h > 0 && h < 100) ? SMALL : (h > 0 && h < 135) ? MEDIUM : FULL;
            v = build(ctx, look);
        }
        try {
            m.updateAppWidget(id, v);
        } catch (RuntimeException ignored) {
            // the home screen went away while drawing; it asks again when it comes back
        }
    }

    private static RemoteViews build(Context ctx, int look) {
        boolean small = look == SMALL;
        SharedPreferences p = prefs(ctx);
        RemoteViews v = new RemoteViews(ctx.getPackageName(), small ? R.layout.tk_widget_small : R.layout.tk_widget);
        boolean has = p.getBoolean("has", false);
        boolean hide = has && p.getBoolean("hide", false);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String ym = p.getString("ym", "");
        boolean thisMonth = !ym.isEmpty() && today.startsWith(ym);
        String month = p.getString("month", "");
        String unknown = ctx.getString(has ? R.string.tk_w_hidden : R.string.tk_w_dash);
        boolean neg = has && !hide && p.getBoolean("neg", false);
        String net = has && !hide ? p.getString("net", "") : unknown;

        v.setTextViewText(neg ? R.id.tk_net_neg : R.id.tk_net, net);
        v.setViewVisibility(R.id.tk_net, neg ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.tk_net_neg, neg ? View.VISIBLE : View.GONE);

        if (small) {
            v.setTextViewText(R.id.tk_net_label, month.isEmpty() ? ctx.getString(R.string.tk_w_net) : ctx.getString(R.string.tk_w_net_of, month));
        } else {
            String book = p.getString("book", "");
            boolean head = look == FULL;
            v.setViewVisibility(R.id.tk_head, head ? View.VISIBLE : View.GONE);
            v.setTextViewText(R.id.tk_title, book.isEmpty() ? ctx.getString(R.string.app_name) : book);
            v.setTextViewText(R.id.tk_month, month.isEmpty() ? ctx.getString(R.string.tk_w_this_month) : month);
            v.setTextViewText(R.id.tk_in_label, p.getString("inLabel", ctx.getString(R.string.tk_w_in)));
            v.setTextViewText(R.id.tk_out_label, p.getString("outLabel", ctx.getString(R.string.tk_w_out)));
            v.setTextViewText(R.id.tk_in, has && !hide ? p.getString("in", "") : unknown);
            v.setTextViewText(R.id.tk_out, has && !hide ? p.getString("out", "") : unknown);
            String note = "";
            if (!has) note = ctx.getString(R.string.tk_w_open);
            else if (hide) note = ctx.getString("privacy".equals(p.getString("why", "")) ? R.string.tk_w_hid_privacy : R.string.tk_w_hid_pin);
            else if (!thisMonth) note = ctx.getString(R.string.tk_w_new_month);
            else if (today.equals(p.getString("day", "")) && !p.getString("dayOut", "").isEmpty()) note = ctx.getString(R.string.tk_w_today, p.getString("dayOut", ""));
            // without the top line, the month (and the book, if there are several) goes in front of the note
            if (!head && has && !hide && thisMonth) {
                String where = book.isEmpty() ? month : book + " · " + month;
                note = note.isEmpty() ? where : where + " · " + note;
            }
            v.setTextViewText(R.id.tk_note, note);
        }

        v.setOnClickPendingIntent(android.R.id.background, open(ctx, null));
        v.setOnClickPendingIntent(R.id.tk_add_in, open(ctx, "in"));
        v.setOnClickPendingIntent(R.id.tk_add_out, open(ctx, "out"));
        return v;
    }

    /** Opens the app; with a kind, the page then opens its income ("in") or expense ("out") form. */
    private static PendingIntent open(Context ctx, String kind) {
        Intent i;
        int code;
        if (kind == null) {
            i = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (i == null) i = new Intent(ctx, MainActivity.class);
            code = 10;
        } else {
            i = new Intent(ctx, MainActivity.class);
            i.setAction(ctx.getPackageName() + ".WIDGET_ADD_" + kind.toUpperCase(Locale.US));
            i.putExtra(EXTRA_ADD, kind);
            code = "in".equals(kind) ? 11 : 12;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent tick(Context ctx) {
        Intent i = new Intent(ctx, TkWidgetProvider.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(ctx, 13, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Draws again just after midnight, so "আজ খরচ" does not stay on into the next day (and a new month says so).
     * A plain, inexact alarm that does not wake the phone: it comes when the phone is next in use.
     */
    private static void nextDay(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 5);
        c.set(Calendar.MILLISECOND, 0);
        try {
            am.setWindow(AlarmManager.RTC, c.getTimeInMillis(), 10 * 60 * 1000L, tick(ctx));
        } catch (RuntimeException ignored) {
            // no alarm: the widget is still drawn whenever the app sends figures
        }
    }

    private static void stopNextDay(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tick(ctx));
    }
}
