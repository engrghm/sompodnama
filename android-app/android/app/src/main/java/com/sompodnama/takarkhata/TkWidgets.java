package com.sompodnama.takarkhata;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The family of home screen widgets: one small receiver for each, so the phone's widget list shows each with its own name
 * and picture. (The first one, এই মাসের হিসাব, is TkWidgetProvider.) What they show comes from the page (TkBoard), how
 * they look is TkWidgetArt's work, and coin and stock prices are fetched by TkWidgetPrices while the app is closed.
 * A widget already on someone's home screen is tied to its class name: these names never change.
 */
public final class TkWidgets {

    private TkWidgets() {}

    /** one kind of widget: its name in the page's list, its receiver, its first size in cells, the parts it draws */
    static final class Kind {
        final String name;
        final Class<? extends Base> cls;
        final int cw, ch;
        final String[] parts;

        Kind(String name, Class<? extends Base> cls, int cw, int ch, String... parts) {
            this.name = name;
            this.cls = cls;
            this.cw = cw;
            this.ch = ch;
            this.parts = parts;
        }

        /** shows prices that move while the app is closed */
        boolean priced() {
            for (String p : parts) if ("coin".equals(p) || "tf".equals(p)) return true;
            return false;
        }

        boolean draws(Set<String> changed) {
            if (changed == null) return true;
            for (String p : parts) if (changed.contains(p)) return true;
            return false;
        }
    }

    static final Kind[] KINDS = {
        new Kind("quick", Quick.class, 4, 1),
        new Kind("today", Today.class, 2, 2, "days"),
        new Kind("recent", Recent.class, 4, 3, "last"),
        new Kind("budget", Budget.class, 4, 2, "buds"),
        new Kind("cats", Cats.class, 4, 2, "cats"),
        new Kind("months", Months.class, 4, 2, "mons"),
        new Kind("calendar", Calendar.class, 4, 3, "days"),
        new Kind("worth", Worth.class, 4, 2, "worth", "coin", "tf"),
        new Kind("coins", Coins.class, 4, 3, "coin"),
        new Kind("stocks", Stocks.class, 4, 3, "tf"),
        new Kind("debts", Debts.class, 4, 2, "debt"),
        new Kind("loans", Loans.class, 2, 2, "loan"),
        new Kind("savings", Savings.class, 4, 2, "save"),
        new Kind("wallets", Wallets.class, 4, 2, "wall"),
        new Kind("targets", Targets.class, 4, 2, "goal"),
        new Kind("notes", Notes.class, 2, 2, "note"),
    };

    public static class Quick extends Base { public Quick() { super("quick"); } }

    public static class Today extends Base { public Today() { super("today"); } }

    public static class Recent extends Base { public Recent() { super("recent"); } }

    public static class Budget extends Base { public Budget() { super("budget"); } }

    public static class Cats extends Base { public Cats() { super("cats"); } }

    public static class Months extends Base { public Months() { super("months"); } }

    public static class Calendar extends Base { public Calendar() { super("calendar"); } }

    public static class Worth extends Base { public Worth() { super("worth"); } }

    public static class Coins extends Base { public Coins() { super("coins"); } }

    public static class Stocks extends Base { public Stocks() { super("stocks"); } }

    public static class Debts extends Base { public Debts() { super("debts"); } }

    public static class Loans extends Base { public Loans() { super("loans"); } }

    public static class Savings extends Base { public Savings() { super("savings"); } }

    public static class Wallets extends Base { public Wallets() { super("wallets"); } }

    public static class Targets extends Base { public Targets() { super("targets"); } }

    public static class Notes extends Base { public Notes() { super("notes"); } }

    abstract static class Base extends AppWidgetProvider {

        private final String kind;

        Base(String kind) {
            this.kind = kind;
        }

        @Override
        public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
            for (int id : ids) paint(ctx, m, id, kind);
            timers(ctx);
        }

        @Override
        public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle options) {
            paint(ctx, m, id, kind);
        }

        @Override
        public void onDisabled(Context ctx) {
            timers(ctx);   // the last one of its kind is gone: what nobody needs any more stops
        }
    }

    static Kind kind(String name) {
        for (Kind k : KINDS) if (k.name.equals(name)) return k;
        return null;
    }

    static int[] ids(Context ctx, Class<?> cls) {
        try {
            int[] all = AppWidgetManager.getInstance(ctx).getAppWidgetIds(new ComponentName(ctx, cls));
            return all != null ? all : new int[0];
        } catch (RuntimeException e) {
            return new int[0];
        }
    }

    /** is any of these on the home screen (pricedOnly: any that shows live prices) */
    static boolean placed(Context ctx, boolean pricedOnly) {
        for (Kind k : KINDS) if ((!pricedOnly || k.priced()) && ids(ctx, k.cls).length > 0) return true;
        return false;
    }

    /** Draws again the widgets that show one of these parts (null: every one of them). */
    static void paint(Context ctx, Set<String> changed) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        for (Kind k : KINDS) {
            if (!k.draws(changed)) continue;
            for (int id : ids(ctx, k.cls)) paint(ctx, m, id, k.name);
        }
    }

    /** the redraw after midnight and the price checks run only while a widget needs them */
    static void timers(Context ctx) {
        try {
            TkWidgetProvider.midnight(ctx);
            TkWidgetPrices.arm(ctx);
        } catch (RuntimeException ignored) {
            // no alarm: the widgets are still drawn whenever the app sends figures
        }
    }

    private static void paint(Context ctx, AppWidgetManager m, int id, String kind) {
        try {
            m.updateAppWidget(id, build(ctx, m.getAppWidgetOptions(id), kind));
        } catch (RuntimeException ignored) {
            // the home screen went away while drawing; it asks again when it comes back
        }
    }

    /** the widget at each size the home screen will show it in: standing, lying down, folded, unfolded */
    static RemoteViews build(Context ctx, Bundle o, String kind) {
        if (Build.VERSION.SDK_INT >= 31 && o != null) {
            ArrayList<SizeF> sizes = o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            Map<SizeF, RemoteViews> by = new LinkedHashMap<>();
            if (sizes != null) {
                for (SizeF s : sizes) {
                    if (s == null || by.size() >= 6 || by.containsKey(s) || !(s.getWidth() > 0) || !(s.getHeight() > 0)) continue;
                    by.put(s, TkWidgetArt.draw(ctx, kind, s.getWidth(), s.getHeight()));
                }
            }
            if (by.size() == 1) return by.values().iterator().next();
            if (!by.isEmpty()) return new RemoteViews(by);
        }
        Kind k = kind(kind);
        int minW = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), maxW = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
        int minH = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0), maxH = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (minW <= 0) minW = k == null ? 180 : k.cw * 82;
        if (maxH <= 0) maxH = k == null ? 180 : k.ch * 90;
        if (maxW < minW) maxW = minW;
        if (minH <= 0 || minH > maxH) minH = maxH;
        // standing: the narrow width with the tall height; lying down: the other two
        RemoteViews tall = TkWidgetArt.draw(ctx, kind, minW, maxH);
        if (maxW == minW && minH == maxH) return tall;
        return new RemoteViews(TkWidgetArt.draw(ctx, kind, maxW, minH), tall);
    }

    // ---- what a tap opens ----

    /** the forms and pages of the app a widget can open; the page has the same names (TK_GO) */
    private static final String[] GO = {
        "in", "out", "debt", "coin", "stock", "asset", "note", "loan",
        "p-home", "p-cash", "p-reports", "p-budget", "p-savings", "p-wallets", "p-debts", "p-loans", "p-notes", "p-coins", "p-stocks", "p-targets",
    };

    static boolean known(String go) {
        for (String g : GO) if (g.equals(go)) return true;
        return false;
    }

    /** Opens the app at that form or page. Each has a request code and an action of its own, so none takes another's place. */
    static PendingIntent open(Context ctx, String go) {
        int at = 0;
        for (int i = 0; i < GO.length; i++) if (GO[i].equals(go)) at = i;
        Intent i = new Intent(ctx, MainActivity.class);
        i.setAction(ctx.getPackageName() + ".WIDGET_GO_" + GO[at].toUpperCase(Locale.US).replace('-', '_'));
        i.putExtra(TkWidgetProvider.EXTRA_ADD, GO[at]);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, 40 + at, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
