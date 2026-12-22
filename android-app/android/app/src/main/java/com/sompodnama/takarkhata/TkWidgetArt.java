package com.sompodnama.takarkhata;

import android.app.PendingIntent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Draws the home screen widgets (TkWidgets) from what the page handed over (TkBoard). Each has its own look, and more than
 * one of it: a single line, a small square, a wide one, a tall one, chosen by the room it is given (in dp) and by the
 * phone's text size, so that nothing is cut. The pieces are small layouts (res/layout/tk_b_*, written by
 * tools/make-widgets.mjs); all colours are named ones, so dark mode changes them by itself.
 */
final class TkWidgetArt {

    /** daily income and expense are always in taka, like the page's own (CASH_CUR) */
    private static final String TK = "BDT";
    private static final String HID = "৳ ••••";

    private final Context ctx;
    private final String pkg;
    private final TkBoard b;
    private final float w, h;
    /** how much larger than normal the phone writes its text */
    private final float fs;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);

    private TkWidgetArt(Context ctx, float w, float h) {
        this.ctx = ctx;
        this.pkg = ctx.getPackageName();
        this.b = new TkBoard(ctx);
        this.w = w;
        this.h = h;
        // measured, not read from the settings: from Android 14 on, small text grows more than large text
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        this.fs = Math.max(1f, Math.min(2f, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12, dm) / 12 / dm.density));
    }

    static RemoteViews draw(Context ctx, String kind, float w, float h) {
        TkWidgetArt a = new TkWidgetArt(ctx, w, h);
        switch (kind) {
            case "today": return a.today();
            case "recent": return a.recent();
            case "budget": return a.budget();
            case "cats": return a.cats();
            case "months": return a.months();
            case "calendar": return a.calendar();
            case "worth": return a.worth();
            case "coins": return a.market("coin", new String[] { "কয়েন" }, R.drawable.tk_i_coins, R.drawable.tk_b_dot_violet, "p-coins", "coin");
            case "stocks": return a.market("tf", new String[] { "TradFi স্টক", "স্টক" }, R.drawable.tk_i_trend, R.drawable.tk_b_dot_blue, "p-stocks", "stock");
            case "debts": return a.debts();
            case "loans": return a.loans();
            case "savings": return a.savings();
            case "wallets": return a.wallets();
            case "targets": return a.targets();
            case "notes": return a.notes();
            default: return a.quick();
        }
    }

    // ================================================================ pieces

    private RemoteViews rv(int layout) {
        return new RemoteViews(pkg, layout);
    }

    /** dp for something that holds text: more when the phone writes larger */
    private float t(float dp) {
        return dp * fs;
    }

    /** one row high */
    private boolean slim() {
        return h < 55 + t(55);
    }

    /** too narrow for anything beside or under the figure; the sooner the larger the phone writes */
    private boolean thinner() {
        return w < Math.max(140, t(110));
    }

    /** a narrow card: names and amounts alone, one below the other */
    private boolean slender() {
        return w < Math.max(230, t(190));
    }

    /** wide enough for two parts side by side */
    private boolean roomy() {
        return w >= Math.max(290, t(235));
    }

    /** room for one figure only: the short form of every widget */
    private boolean brief() {
        return slim() || thinner();
    }

    /** the room under the top line of a card */
    private float bodyH() {
        return h - 54;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** how wide a text is, in dp, in the phone's own font */
    private float wide(String s, float sp, boolean bold) {
        pen.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        pen.setTextSize(sp * fs * 8);   // measured large, so that rounding does not add up
        return pen.measureText(s) / 8 + 1;
    }

    private float wide(String s, float sp) {
        return wide(s, sp, false);
    }

    /** the first of these that fits this many dp, or the last one */
    private String pick(float room, float sp, boolean bold, List<String> texts) {
        for (String s : texts) if (wide(s, sp, bold) <= room) return s;
        return texts.get(texts.size() - 1);
    }

    private String pick(float room, float sp, String... texts) {
        return pick(room, sp, false, Arrays.asList(texts));
    }

    /** an amount in the longest form that fits this many dp at this text size (bold, as all amounts are) */
    private String fit(double v, String cur, float room, float sp) {
        return pick(room, sp, true, TkBoard.forms(v, cur));
    }

    /** the forms of an amount with a word or a sign before and after it */
    private static List<String> with(String before, List<String> forms, String after) {
        List<String> out = new ArrayList<>();
        for (String f : forms) out.add(before + f + after);
        return out;
    }

    /** an amount and the word that says what it is; the word goes when there is no room for both */
    private String tag(String before, double v, String after, float room, float sp) {
        List<String> forms = TkBoard.forms(v, TK), all = with(before, forms, after);
        all.addAll(forms);
        return pick(room, sp, true, all);
    }

    /** a longer text cut to this many dp, with … at its end, never in the middle of a letter */
    private String cut(String s, float room, float sp) {
        if (wide(s, sp, true) <= room) return s;
        BreakIterator it = BreakIterator.getCharacterInstance();
        it.setText(s);
        int end = 0;
        for (int i = it.next(); i != BreakIterator.DONE && wide(s.substring(0, i) + "…", sp, true) <= room; i = it.next()) end = i;
        return s.substring(0, end).trim() + "…";
    }

    private void show(RemoteViews v, int id, boolean on) {
        v.setViewVisibility(id, on ? View.VISIBLE : View.GONE);
    }

    /** puts text there, or takes the line away when there is none */
    private void say(RemoteViews v, int id, String s) {
        v.setTextViewText(id, s);
        show(v, id, !s.isEmpty());
    }

    private void put(RemoteViews v, RemoteViews piece) {
        put(v, R.id.tkb_body, piece);
    }

    /** into that part of a widget; a piece that found no room (null) stays away */
    private static void put(RemoteViews v, int id, RemoteViews piece) {
        if (piece != null) v.addView(id, piece);
    }

    private void fill(RemoteViews v) {
        put(v, rv(R.layout.tk_b_fill));
    }

    /** a drawable that fills by level: 0..1 */
    private void level(RemoteViews v, int id, double part) {
        v.setInt(id, "setImageLevel", (int) Math.round(Math.max(0, Math.min(1, part)) * 10000));
    }

    private PendingIntent open(String go) {
        return TkWidgets.open(ctx, go);
    }

    /** the card every widget sits on: icon, name (the longest of its forms that fits), and the small buttons in its top line */
    private RemoteViews card(int icon, int dot, String[] title, String go, String... buttons) {
        RemoteViews v = rv(R.layout.tk_b_card);
        String[] fits = thinner() ? new String[0] : w < 200 && buttons.length > 1 ? Arrays.copyOf(buttons, 1) : buttons;
        float room = w - 28 - 38 * fits.length;
        String name = pick(room, 13, true, Arrays.asList(title));
        v.setImageViewResource(R.id.tkb_ic, icon);
        v.setInt(R.id.tkb_ic, "setBackgroundResource", dot);
        v.setTextViewText(R.id.tkb_title, name);
        buttons(v, fits);
        // a narrow card keeps its name whole: the icon gives way first
        show(v, R.id.tkb_ic, room - 34 >= wide(name, 13, true));
        show(v, R.id.tkb_side, false);
        v.setOnClickPendingIntent(android.R.id.background, open(go));
        v.removeAllViews(R.id.tkb_body);
        return v;
    }

    /** "minus": write an expense; "refresh": fetch prices; anything else: a plus that opens that form */
    private void buttons(RemoteViews v, String... which) {
        boolean minus = false, plus = false, refresh = false;
        for (String s : which) {
            if ("minus".equals(s)) {
                minus = true;
                v.setOnClickPendingIntent(R.id.tkb_minus, open("out"));
            } else if ("refresh".equals(s)) {
                refresh = true;
                v.setOnClickPendingIntent(R.id.tkb_ref, TkWidgetPrices.tap(ctx));
            } else {
                plus = true;
                v.setOnClickPendingIntent(R.id.tkb_plus, open(s));
                v.setContentDescription(R.id.tkb_plus, "in".equals(s) ? "আয় লিখুন" : "নতুন লিখুন");
            }
        }
        show(v, R.id.tkb_minus, minus);
        show(v, R.id.tkb_plus, plus);
        show(v, R.id.tkb_ref, refresh);
    }

    /** the small text at the right of the top line, when there is room for it beside the name */
    private void side(RemoteViews v, String[] title, String s, int buttons) {
        if (!s.isEmpty() && w - 28 - 34 - 38 * buttons >= wide(title[0], 13, true) + wide(s, 11) + 8) say(v, R.id.tkb_side, s);
    }

    /** so low that the label and the figure of the one-line form stand side by side */
    private boolean thin() {
        return h < 8 + t(42);
    }

    /** the room for the figure of the one-line form beside this many buttons, with no icon */
    private float lineRoom(int buttons) {
        return thin() ? w - 30 - 36 * buttons : w - 20 - 44 * buttons;
    }

    /** What of the one-line form has room: { which form of the figure, how many of the buttons }. A button gives way before
     *  the figure has to take its shortest forms. */
    private int[] share(List<String> value, int buttons) {
        int max = w >= 150 ? buttons : 0, n = value.size();
        for (int round = 0; round < 2; round++) {
            for (int k = max; k >= (round == 0 ? Math.min(1, max) : 0); k--) {
                for (int i = 0; i < (round == 0 ? Math.min(3, n) : n); i++) {
                    if (wide(value.get(i), thin() ? 15 : 13, true) <= lineRoom(k)) return new int[] { i, k };
                }
            }
        }
        return new int[] { n - 1, 0 };
    }

    /** the label and the figure of the one-line form; the icon stays when both are whole beside it */
    private void lineText(RemoteViews v, String[] label, String value, int buttons) {
        float room = lineRoom(buttons);
        boolean icon;
        String l;
        if (thin()) {
            // the figure first, then the label, then the icon, as far as there is room
            float left = room - (value.isEmpty() ? 0 : wide(value, 15, true));
            l = pick(left, 12, label);
            if (left < Math.min(wide(l, 12), t(56))) l = "";
            icon = left - (l.isEmpty() ? 0 : wide(l, 12)) >= 32;
        } else {
            l = pick(room - 44, 11, label);
            icon = wide(value, 13, true) <= room - 44 && (wide(l, 11) <= room - 44 || wide(l, 11) > room);
            if (!icon) l = pick(room, 11, label);
        }
        v.setTextViewText(R.id.tkb_title, l);
        v.setTextViewText(R.id.tkb_n, value);
        show(v, R.id.tkb_ic, icon);
    }

    /** The short form of every widget: one figure and its label. One row high: all in one line, with the buttons; narrow but
     *  higher: the name on top, the figure large, the label under it. */
    private RemoteViews one(int icon, int dot, String[] title, String[] label, List<String> value, String go, String... buttons) {
        if (!slim()) {
            RemoteViews v = card(icon, dot, title, go, buttons);
            fill(v);
            put(v, big(pick(w - 28, 17, true, value), label == title ? "" : pick(w - 28, 12, label)));
            fill(v);
            return v;
        }
        int[] s = share(value, buttons.length);
        if (thin() && s[1] == 0 && wide(value.get(s[0]), 15, true) > lineRoom(0)) return lone(R.layout.tk_b_lone, value.get(s[0]), go);
        RemoteViews v = rv(thin() ? R.layout.tk_b_thin : R.layout.tk_b_slim);
        v.setImageViewResource(R.id.tkb_ic, icon);
        v.setInt(R.id.tkb_ic, "setBackgroundResource", dot);
        buttons(v, Arrays.copyOf(buttons, s[1]));
        lineText(v, label, value.get(s[0]), s[1]);
        v.setOnClickPendingIntent(android.R.id.background, open(go));
        return v;
    }

    /** the smallest of all: a figure that is longer than its room gets smaller letters */
    private RemoteViews lone(int layout, String value, String go) {
        RemoteViews v = rv(layout);
        v.setTextViewText(R.id.tkb_n, value);
        v.setOnClickPendingIntent(android.R.id.background, open(go));
        return v;
    }

    private RemoteViews big(String n, String sub) {
        RemoteViews v = rv(R.layout.tk_b_big);
        v.setTextViewText(R.id.tkb_n, n);
        say(v, R.id.tkb_s, sub);
        return v;
    }

    private RemoteViews fact(String name, String value) {
        RemoteViews v = rv(R.layout.tk_b_fact);
        v.setTextViewText(R.id.tkf_t, name);
        v.setTextViewText(R.id.tkf_v, value);
        return v;
    }

    /** a small line, what on the left and how much on the right, in the longest words that fit beside each other; null when
     *  not even the shortest do */
    private RemoteViews fact(float room, List<String> value, String... names) {
        int n = value.size();
        for (String name : names) for (int i = 0; i < (name.equals(names[names.length - 1]) ? n : Math.min(3, n)); i++) if (wide(name, 11) + wide(value.get(i), 12, true) + 7 <= room) return fact(name, value.get(i));
        return null;
    }

    /** profit or loss: the percent in a small pill, the amount beside it */
    private RemoteViews gain(double amount, double base, String cur, boolean hero, float room) {
        boolean up = amount > 0.004999, down = amount < -0.004999;
        RemoteViews v = rv(up ? (hero ? R.layout.tk_b_hgain_up : R.layout.tk_b_gain_up) : down ? (hero ? R.layout.tk_b_hgain_down : R.layout.tk_b_gain_down) : (hero ? R.layout.tk_b_hgain_flat : R.layout.tk_b_gain_flat));
        String pc = base > 0 ? TkBoard.pct(amount / base * 100, Math.abs(amount / base) >= 10 ? 0 : 1) : "";
        say(v, R.id.tkg_p, pc);
        String word = up ? "লাভ " : down ? "ক্ষতি " : "লাভ-ক্ষতি ", sum = "";
        float left = room - (pc.isEmpty() ? 0 : wide(pc, 12, true) + 24);
        // the exact amount without its word before a rounded one with it; the percent stands alone when no form fits beside it
        List<String> forms = TkBoard.forms(Math.abs(amount), cur);
        for (int i = 0; i < forms.size() && sum.isEmpty(); i++) sum = pick(left, 12, word + forms.get(i), forms.get(i), "");
        say(v, R.id.tkg_t, sum.isEmpty() && pc.isEmpty() ? forms.get(forms.size() - 1) : sum);
        return v;
    }

    /** one below the other, as many as fit: spread out evenly when they fill the room, else from the top, a little apart */
    private void list(RemoteViews v, List<RemoteViews> rows, float each, float room) {
        int cap = Math.max(1, (int) ((room + 3) / each)), n = Math.min(cap, rows.size());
        int gaps = n < cap ? Math.min(3, (int) ((room - n * each) / n / 6)) : 0;
        if (gaps > 0) put(v, rv(R.layout.tk_b_gap));
        for (int i = 0; i < n; i++) {
            if (n == cap) fill(v);
            put(v, rows.get(i));
            if (i < n - 1) for (int g = 0; g < gaps; g++) put(v, rv(R.layout.tk_b_gap));
        }
        fill(v);
    }

    // ---- when there is nothing to show

    /** the PIN lock or the privacy mode hides the figures, or the page has not sent them yet; null when they are here */
    private String away(String part) {
        String why = b.why();
        if ("privacy".equals(why)) return "প্রাইভেসি মোড চালু, তাই এখানে কিছু দেখানো হচ্ছে না";
        if (!why.isEmpty()) return "পিন লক চালু, তাই এখানে কিছু দেখানো হচ্ছে না";
        return b.part(part) == null ? "খাতা খুললে এখানে হিসাব আসবে" : null;
    }

    private void state(RemoteViews v, int layout, int icon, String text) {
        RemoteViews s = rv(layout);
        s.setImageViewResource(R.id.tke_i, icon);
        // a low card has room for the words only
        show(s, R.id.tke_i, h >= t(150));
        // a small one says the first sentence only, or its first part
        int stop = text.indexOf('।') + 1, comma = text.indexOf(',');
        s.setTextViewText(R.id.tke_t, wide(text, 12) <= (w - 28) * 2.4f || stop + comma < 0 ? text : text.substring(0, stop > 0 ? stop : comma));
        put(v, s);
    }

    private RemoteViews none(int icon, int dot, String[] title, String go, String text, String... buttons) {
        boolean hid = !b.why().isEmpty();
        if (brief()) return one(icon, dot, title, title, just(hid ? HID : "—"), go, buttons);
        RemoteViews v = card(icon, dot, title, go, buttons);
        state(v, R.layout.tk_b_state, hid ? R.drawable.tk_i_lock : icon, text);
        return v;
    }

    private static List<String> just(String s) {
        return Collections.singletonList(s);
    }

    private static final String NEW_MONTH = "নতুন মাস: খাতা খুললে এই মাসের হিসাব আসবে";

    // ================================================================ দ্রুত লেখা

    private static final Object[][] QUICK = {
        { "out", "ব্যয়", R.drawable.tk_i_minus, R.layout.tk_b_q_red, R.layout.tk_b_qs_red, R.layout.tk_b_qt_red },
        { "in", "আয়", R.drawable.tk_i_plus, R.layout.tk_b_q_green, R.layout.tk_b_qs_green, R.layout.tk_b_qt_green },
        { "debt", "পাবো-দিবো", R.drawable.tk_i_swap, R.layout.tk_b_q_amber, R.layout.tk_b_qs_amber, R.layout.tk_b_qt_amber },
        { "coin", "কয়েন", R.drawable.tk_i_coins, R.layout.tk_b_q_violet, R.layout.tk_b_qs_violet, R.layout.tk_b_qt_violet },
        { "stock", "স্টক", R.drawable.tk_i_trend, R.layout.tk_b_q_blue, R.layout.tk_b_qs_blue, R.layout.tk_b_qt_blue },
        { "asset", "সম্পদ", R.drawable.tk_i_building, R.layout.tk_b_q_teal, R.layout.tk_b_qs_teal, R.layout.tk_b_qt_teal },
        { "note", "নোট", R.drawable.tk_i_pencil, R.layout.tk_b_q_pink, R.layout.tk_b_qs_pink, R.layout.tk_b_qt_pink },
        { "loan", "লোন", R.drawable.tk_i_percent, R.layout.tk_b_q_slate, R.layout.tk_b_qs_slate, R.layout.tk_b_qt_slate },
    };

    /** round buttons, one tap to each form; no figures, so it works behind the PIN lock too */
    private RemoteViews quick() {
        float widest = 0;
        for (Object[] q : QUICK) widest = Math.max(widest, wide((String) q[1], 11));
        boolean names = h >= 12 + 47 + t(17) && widest + 14 <= w / 2, low = h < 52;
        float each = names ? Math.max(62, widest + 4) : 48, tall = names ? 49 + t(17) : 44;
        int rows = h - 12 >= tall * 2 ? 2 : 1, cols = clamp((int) ((w - 12) / each), 2, rows == 2 ? 4 : 8), n = Math.min(QUICK.length, cols * rows);
        RemoteViews v = rv(low ? R.layout.tk_b_quick_s : R.layout.tk_b_quick);
        v.removeAllViews(R.id.tkb_body);
        for (int r = 0; r * cols < n; r++) {
            RemoteViews row = rv(R.layout.tk_b_qrow);
            for (int i = r * cols; i < Math.min(n, (r + 1) * cols); i++) {
                Object[] q = QUICK[i];
                RemoteViews x = rv((Integer) q[names ? 3 : low ? 5 : 4]);
                x.setImageViewResource(R.id.tkx_i, (Integer) q[2]);
                if (names) x.setTextViewText(R.id.tkx_t, (String) q[1]);
                x.setContentDescription(R.id.tkx_b, q[1] + " লিখুন");
                x.setOnClickPendingIntent(R.id.tkx_b, open((String) q[0]));
                x.setOnClickPendingIntent(R.id.tkx_i, open((String) q[0]));
                row.addView(R.id.tkb_cells, x);
            }
            put(v, row);
        }
        v.setOnClickPendingIntent(android.R.id.background, open("p-home"));
        return v;
    }

    // ================================================================ আজকের খরচ

    /** money spent on a day, from the "days" part: {"2026-12-22": 1250} */
    private static double spent(JSONObject days, int day) {
        return Math.max(0, TkBoard.num(days, TkBoard.ymd(day)));
    }

    private RemoteViews today() {
        final String[] title = { "আজকের খরচ", "আজ খরচ" };
        final String go = "p-cash";
        final int ic = R.drawable.tk_i_basket, dot = R.drawable.tk_b_dot_red;
        String away = away("days");
        if (away != null) return none(ic, dot, title, go, away, "minus");
        JSONObject days = b.part("days").optJSONObject("d");
        double[] d = new double[7];
        double sum = 0, top = 0;
        for (int i = 0; i < 7; i++) {
            d[i] = spent(days, b.today - 6 + i);
            sum += d[i];
            top = Math.max(top, d[i]);
        }
        if (brief()) return one(ic, dot, title, title, TkBoard.forms(d[6], TK), go, "minus");
        boolean wide = w >= Math.max(250, t(200));
        float room = bodyH(), col = wide ? (w - 44) / 2 : w - 28;
        double diff = d[6] - d[5];
        String way = diff > 0 ? " বেশি" : " কম", than = "গতকালের চেয়ে";
        String sub = d[5] <= 0 ? (d[6] <= 0 ? "গতকালও খরচ নেই" : "গতকাল খরচ ছিল না") : Math.abs(diff) < 0.005 ? "গতকালের সমান"
            : pick(col, 12, than + " " + fit(Math.abs(diff), TK, col - wide(than + "  বেশি", 12), 12) + way, than + way);
        RemoteViews v = card(ic, dot, title, go, "minus"), big = big(fit(d[6], TK, col, 17), sub);
        RemoteViews chart = rv(R.layout.tk_b_days);
        StringBuilder say = new StringBuilder("শেষ ৭ দিনের খরচ: ");
        int[] bar = { R.id.tkd_0, R.id.tkd_1, R.id.tkd_2, R.id.tkd_3, R.id.tkd_4, R.id.tkd_5, R.id.tkd_6 };
        int[] name = { R.id.tkd_l0, R.id.tkd_l1, R.id.tkd_l2, R.id.tkd_l3, R.id.tkd_l4, R.id.tkd_l5, R.id.tkd_l6 };
        boolean named = dayNames((wide ? col : w - 28) / 7);
        for (int i = 0; i < 7; i++) {
            int day = b.today - 6 + i;
            level(chart, bar[i], top > 0 && d[i] > 0 ? Math.max(0.06, d[i] / top) : 0);
            chart.setTextViewText(name[i], named ? TkBoard.DOW1[TkBoard.dow(day)] : "");
            say.append(i > 0 ? ", " : "").append(b.dayName(day)).append(" ").append(TkBoard.money(d[i], TK));
        }
        chart.setContentDescription(R.id.tkb_chart, say.toString());
        RemoteViews week = fact(col, TkBoard.forms(sum, TK), "৭ দিনে মোট", "৭ দিনে", "মোট"), avg = fact(col, TkBoard.forms(sum / 7, TK), "দিনে গড়ে", "গড়ে");
        if (wide && h < t(210)) {
            RemoteViews p = rv(R.layout.tk_b_panes);
            put(p, R.id.tkb_left, big);
            put(p, R.id.tkb_left, rv(R.layout.tk_b_fill));
            float left = room - t(53);
            if (left >= t(20)) put(p, R.id.tkb_left, week);
            if (left >= t(40)) put(p, R.id.tkb_left, avg);
            put(p, R.id.tkb_right, chart);
            put(v, p);
            return v;
        }
        put(v, big);
        float left = room - t(53);
        if (left >= 120 + t(40)) {
            put(v, week);
            put(v, avg);
        }
        if (left >= t(38)) put(v, chart);
        else fill(v);
        return v;
    }

    /** the letters of the days fit in columns this wide */
    private boolean dayNames(float column) {
        for (String s : TkBoard.DOW1) if (wide(s, 10, true) > column) return false;
        return true;
    }

    // ================================================================ শেষ লেখাগুলো

    /** the drawing for a kind of income or expense (the page sends the name of its own icon) */
    static int catIcon(String name) {
        switch (name) {
            case "basket": return R.drawable.tk_i_basket;
            case "food": return R.drawable.tk_i_food;
            case "bus": return R.drawable.tk_i_bus;
            case "home": return R.drawable.tk_i_home;
            case "bolt": return R.drawable.tk_i_bolt;
            case "heart": return R.drawable.tk_i_heart;
            case "cap": return R.drawable.tk_i_cap;
            case "users": return R.drawable.tk_i_users;
            case "bag": return R.drawable.tk_i_bag;
            case "percent": return R.drawable.tk_i_percent;
            case "gift": return R.drawable.tk_i_gift;
            case "briefcase": return R.drawable.tk_i_briefcase;
            case "store": return R.drawable.tk_i_store;
            case "key": return R.drawable.tk_i_key;
            case "spark": return R.drawable.tk_i_spark;
            case "trend": return R.drawable.tk_i_trend;
            case "coins": return R.drawable.tk_i_coins;
            case "swap": return R.drawable.tk_i_swap;
            default: return R.drawable.tk_i_tag;
        }
    }

    private RemoteViews recent() {
        final String[] title = { "শেষ লেখাগুলো", "শেষ লেখা" };
        final String go = "p-cash";
        final int ic = R.drawable.tk_i_list, dot = R.drawable.tk_b_dot_blue;
        String away = away("last");
        if (away != null) return none(ic, dot, title, go, away, "minus", "in");
        List<JSONObject> rows = TkBoard.rows(b.part("last"), "rows");
        if (rows.isEmpty()) return none(ic, dot, title, go, "এখনও কিছু লেখা হয়নি", "minus", "in");
        if (brief()) {
            JSONObject r = rows.get(0);
            String name = r.optString("t");
            return one(ic, dot, title, new String[] { name.isEmpty() ? r.optString("c") : name }, with("in".equals(r.optString("y")) ? "+" : "−", TkBoard.forms(TkBoard.num(r, "a"), TK), ""), go, "minus", "in");
        }
        RemoteViews v = card(ic, dot, title, go, "minus", "in");
        boolean small = slender();
        List<RemoteViews> out = new ArrayList<>();
        for (JSONObject r : rows) {
            boolean in = "in".equals(r.optString("y"));
            RemoteViews x = rv(small ? (in ? R.layout.tk_b_rows_in : R.layout.tk_b_rows_out) : (in ? R.layout.tk_b_row_in : R.layout.tk_b_row_out));
            String name = r.optString("t"), cat = r.optString("c");
            x.setTextViewText(R.id.tkr_t, name.isEmpty() ? cat : name);
            x.setTextViewText(R.id.tkr_v, pick(small ? (w - 28) * 0.55f : Math.max(120, (w - 70) * 0.5f), small ? 12 : 13, true, with(in ? "+" : "−", TkBoard.forms(TkBoard.num(r, "a"), TK), "")));
            if (!small) {
                x.setImageViewResource(R.id.tkr_ic, catIcon(r.optString("k")));
                String when = b.dayName(TkBoard.day(r.optString("d")));
                x.setTextViewText(R.id.tkr_m, name.isEmpty() || name.equals(cat) ? when : cat + ", " + when);
            }
            out.add(x);
        }
        list(v, out, small ? Math.max(27, t(21)) : Math.max(42, t(38)), bodyH());
        return v;
    }

    // ================================================================ বাজেট

    private RemoteViews budget() {
        final String[] title = { "বাজেট" };
        final String go = "p-budget";
        final int ic = R.drawable.tk_i_gauge, dot = R.drawable.tk_b_dot_amber;
        String away = away("buds");
        if (away != null) return none(ic, dot, title, go, away, "minus");
        JSONObject o = b.part("buds");
        if (!b.month().equals(o.optString("m"))) return none(ic, dot, title, go, NEW_MONTH, "minus");
        List<JSONObject> rows = TkBoard.rows(o, "rows");
        if (rows.isEmpty()) return none(ic, dot, title, go, "এই মাসের কোনো বাজেট নেই। চাপ দিয়ে বাজেট ঠিক করুন।", "minus");
        // the one nearest its limit first
        rows.sort((x, y) -> Double.compare(used(y), used(x)));
        if (brief()) {
            JSONObject r = rows.get(0);
            double left = TkBoard.num(r, "l") - TkBoard.num(r, "s");
            String n = r.optString("n");
            return one(ic, dot, title, left < 0 ? new String[] { n + ": সীমা ছাড়িয়েছে", n + ": বেশি" } : new String[] { n + ": বাকি" }, TkBoard.forms(Math.abs(left), TK), go, "minus");
        }
        RemoteViews v = card(ic, dot, title, go, "minus");
        int[] now = TkBoard.date(b.today);
        int days = TkBoard.daysIn(now[0], now[1]) - now[2] + 1;
        side(v, title, "মাস শেষ হতে " + TkBoard.bn(days) + " দিন", 1);
        List<RemoteViews> out = new ArrayList<>();
        for (JSONObject r : rows) {
            double use = used(r), left = TkBoard.num(r, "l") - TkBoard.num(r, "s");
            RemoteViews x = rv(use > 1 ? R.layout.tk_b_bar_over : use >= 0.8 ? R.layout.tk_b_bar_warn : R.layout.tk_b_bar_ok);
            x.setTextViewText(R.id.tkp_t, r.optString("n"));
            x.setTextViewText(R.id.tkp_v, tag("", Math.abs(left), left < 0 ? " বেশি" : " বাকি", (w - 28) * 0.62f, 12));
            level(x, R.id.tkp_b, use > 0 ? Math.max(0.03, use) : 0);
            x.setContentDescription(R.id.tkp_b, TkBoard.pct(use * 100, 0).replace("+", "") + " খরচ হয়েছে");
            out.add(x);
        }
        float room = bodyH(), each = Math.max(38, t(32));
        if (h >= t(240) && room - t(53) >= each * Math.min(5, rows.size())) {
            // a tall one: what is left of all budgets together on top
            double left = 0;
            for (JSONObject r : rows) left += TkBoard.num(r, "l") - TkBoard.num(r, "s");
            put(v, big(fit(Math.abs(left), TK, w - 28, 17), pick(w - 28, 12, left < 0 ? "সব বাজেট মিলিয়ে সীমার বেশি" : "সব বাজেট মিলিয়ে বাকি", left < 0 ? "সীমার বেশি" : "মোট বাকি")));
            room -= t(53);
        }
        list(v, out, each, room);
        return v;
    }

    /** how much of a budget is spent: 1 = all of it */
    private static double used(JSONObject r) {
        double l = TkBoard.num(r, "l"), s = TkBoard.num(r, "s");
        return l > 0 ? s / l : s > 0 ? 9 : 0;
    }

    // ================================================================ কোথায় খরচ

    private static final int[] SEG = { R.drawable.tk_b_seg_0, R.drawable.tk_b_seg_1, R.drawable.tk_b_seg_2, R.drawable.tk_b_seg_3, R.drawable.tk_b_seg_4, R.drawable.tk_b_seg_5, R.drawable.tk_b_seg_6 };
    private static final int[] KEY = { R.drawable.tk_b_key_0, R.drawable.tk_b_key_1, R.drawable.tk_b_key_2, R.drawable.tk_b_key_3, R.drawable.tk_b_key_4, R.drawable.tk_b_key_5, R.drawable.tk_b_key_6 };
    private static final int[] PIECE = { R.id.tks_0, R.id.tks_1, R.id.tks_2, R.id.tks_3, R.id.tks_4, R.id.tks_5, R.id.tks_6 };

    private RemoteViews cats() {
        final String[] title = { "কোথায় খরচ", "খরচ" };
        final String go = "p-reports";
        final int ic = R.drawable.tk_i_tag, dot = R.drawable.tk_b_dot_violet;
        String away = away("cats");
        if (away != null) return none(ic, dot, title, go, away);
        JSONObject o = b.part("cats");
        if (!b.month().equals(o.optString("m"))) return none(ic, dot, title, go, NEW_MONTH);
        List<JSONObject> rows = TkBoard.rows(o, "rows");
        double total = TkBoard.num(o, "t");
        if (rows.isEmpty() || total <= 0) return none(ic, dot, title, go, "এই মাসে এখনও কোনো খরচ লেখা হয়নি");
        String month = TkBoard.monthName(o.optString("m"));
        if (brief()) return one(ic, dot, title, new String[] { "সবচেয়ে বেশি: " + rows.get(0).optString("n"), rows.get(0).optString("n") }, TkBoard.forms(TkBoard.num(rows.get(0), "v"), TK), go);
        RemoteViews v = card(ic, dot, title, go);
        side(v, title, month, 0);
        boolean panes = roomy() && h < t(235);
        float room = bodyH(), col = panes ? (w - 44) * 4 / 9 : w - 28;
        RemoteViews big = big(fit(total, TK, col, 17), w >= 200 && !panes ? month + " মাসের মোট খরচ" : "মোট খরচ");
        RemoteViews stack = rv(R.layout.tk_b_stack);
        StringBuilder say = new StringBuilder();
        int n = Math.min(PIECE.length, rows.size());
        double to = 0;
        for (int i = 0; i < PIECE.length; i++) {
            show(stack, PIECE[i], i < n);
            if (i >= n) continue;
            JSONObject r = rows.get(i);
            to += TkBoard.num(r, "v");
            stack.setImageViewResource(PIECE[i], SEG[clamp(r.optInt("c", 6), 0, 6)]);
            level(stack, PIECE[i], i == n - 1 ? 1 : to / total);
            say.append(i > 0 ? ", " : "").append(r.optString("n")).append(" ").append(TkBoard.pct(TkBoard.num(r, "v") / total * 100, 0).replace("+", ""));
        }
        stack.setContentDescription(R.id.tkb_chart, say.toString());
        float legW = panes ? (w - 44) * 5 / 9 : w - 28, each = Math.max(22, t(19));
        List<RemoteViews> legs = new ArrayList<>();
        // the share in percent stands beside all of them, or none
        boolean shares = true;
        for (int i = 0; i < n; i++) shares &= legW - 24 - wide(fit(TkBoard.num(rows.get(i), "v"), TK, legW * 0.45f, 12), 12, true) >= 74 + 30 * fs;
        for (int i = 0; i < n; i++) {
            JSONObject r = rows.get(i);
            double val = TkBoard.num(r, "v");
            RemoteViews x = rv(R.layout.tk_b_leg);
            x.setInt(R.id.tkl_d, "setBackgroundResource", KEY[clamp(r.optInt("c", 6), 0, 6)]);
            x.setTextViewText(R.id.tkl_t, r.optString("n"));
            say(x, R.id.tkl_p, shares ? TkBoard.pct(val / total * 100, 0).replace("+", "") : "");
            x.setTextViewText(R.id.tkl_v, fit(val, TK, legW * 0.45f, 12));
            legs.add(x);
        }
        if (panes) {
            RemoteViews p = rv(R.layout.tk_b_panes_r);
            p.addView(R.id.tkb_left, big);
            p.addView(R.id.tkb_left, stack);
            for (int i = 0; i < Math.min(legs.size(), Math.max(1, (int) ((room + 2) / each))); i++) p.addView(R.id.tkb_right, legs.get(i));
            put(v, p);
            return v;
        }
        put(v, big);
        put(v, stack);
        float left = room - t(53) - 24;
        if (left >= each - 3) list(v, legs, each, left);
        else fill(v);
        return v;
    }

    // ================================================================ ৬ মাসের আয়-ব্যয়

    private RemoteViews months() {
        final String[] title = { "৬ মাসের আয়-ব্যয়", "আয়-ব্যয়" };
        final String go = "p-reports";
        final int ic = R.drawable.tk_i_bars, dot = R.drawable.tk_b_dot_green;
        String away = away("mons");
        if (away != null) return none(ic, dot, title, go, away);
        // the page's six months; in a new month they move one to the left and the new one is still empty
        double[] in = new double[6], out = new double[6];
        String[] ym = new String[6];
        double top = 0, inSum = 0, outSum = 0;
        int filled = 0;
        int[] now = TkBoard.date(b.today);
        List<JSONObject> rows = TkBoard.rows(b.part("mons"), "rows");
        for (int i = 0; i < 6; i++) {
            int k = now[0] * 12 + now[1] - 1 - 5 + i;
            ym[i] = String.format(java.util.Locale.US, "%04d-%02d", k / 12, k % 12 + 1);
            for (JSONObject r : rows) {
                if (!ym[i].equals(r.optString("m"))) continue;
                in[i] = TkBoard.num(r, "i");
                out[i] = TkBoard.num(r, "o");
            }
            top = Math.max(top, Math.max(in[i], out[i]));
            inSum += in[i];
            outSum += out[i];
            if (in[i] > 0 || out[i] > 0) filled++;
        }
        if (filled == 0) return none(ic, dot, title, go, "এখনও কোনো আয় বা ব্যয় লেখা হয়নি");
        double kept = inSum - outSum;
        if (brief()) return one(ic, dot, title, kept >= 0 ? new String[] { "৬ মাসে হাতে রইল", "হাতে রইল" } : new String[] { "৬ মাসে আয়ের চেয়ে বেশি খরচ", "আয়ের চেয়ে বেশি খরচ", "বেশি খরচ" }, TkBoard.forms(Math.abs(kept), TK), go);
        boolean panes = roomy() && h < t(215);
        float room = bodyH(), chartW = panes ? (w - 44) * 5 / 9 : w - 28, col = panes ? (w - 44) * 4 / 9 : w - 28;
        RemoteViews v = card(ic, dot, title, go), chart = rv(chartW < 135 ? R.layout.tk_b_months_s : chartW < 420 ? R.layout.tk_b_months : R.layout.tk_b_months_l);
        int[] bi = { R.id.tkm_i0, R.id.tkm_i1, R.id.tkm_i2, R.id.tkm_i3, R.id.tkm_i4, R.id.tkm_i5 }, bo = { R.id.tkm_o0, R.id.tkm_o1, R.id.tkm_o2, R.id.tkm_o3, R.id.tkm_o4, R.id.tkm_o5 };
        int[] name = { R.id.tkm_l0, R.id.tkm_l1, R.id.tkm_l2, R.id.tkm_l3, R.id.tkm_l4, R.id.tkm_l5 };
        StringBuilder say = new StringBuilder();
        // the short names of all six months, or their numbers when one name does not fit, or nothing
        boolean names = true, nums = wide(TkBoard.bn(12), 10, true) <= chartW / 6;
        for (int i = 0; i < 6; i++) names &= wide(TkBoard.monthShort(ym[i]), 10, i == 5) + 1 <= chartW / 6;
        for (int i = 0; i < 6; i++) {
            level(chart, bi[i], in[i] > 0 ? Math.max(0.03, in[i] / top) : 0);
            level(chart, bo[i], out[i] > 0 ? Math.max(0.03, out[i] / top) : 0);
            chart.setTextViewText(name[i], names ? TkBoard.monthShort(ym[i]) : nums ? TkBoard.bn(Integer.parseInt(ym[i].substring(5))) : "");
            say.append(i > 0 ? ". " : "").append(TkBoard.monthName(ym[i])).append(": আয় ").append(TkBoard.money(in[i], TK)).append(", ব্যয় ").append(TkBoard.money(out[i], TK));
        }
        chart.setContentDescription(R.id.tkb_chart, say.toString());
        RemoteViews keys = rv(R.layout.tk_b_key2);
        keys.setTextViewText(R.id.tkk_i, "আয়");
        keys.setTextViewText(R.id.tkk_o, "ব্যয়");
        RemoteViews big = big(fit(Math.abs(kept), TK, col, 17), pick(col, 12, kept >= 0 ? "৬ মাসে হাতে রইল" : "আয়ের চেয়ে বেশি খরচ", kept >= 0 ? "হাতে রইল" : "বেশি খরচ"));
        if (panes) {
            RemoteViews p = rv(R.layout.tk_b_panes_r);
            put(p, R.id.tkb_left, big);
            // too low for bars one can read: the two averages stand in their place
            boolean low = room < t(80);
            float left = room - t(53);
            int side = low ? R.id.tkb_right : R.id.tkb_left;
            put(p, side, rv(R.layout.tk_b_fill));
            if (low || left >= t(20)) put(p, side, fact(low ? chartW : col, TkBoard.forms(inSum / filled, TK), "মাসে গড় আয়", "গড় আয়", "আয়"));
            if (low || left >= t(40)) put(p, side, fact(low ? chartW : col, TkBoard.forms(outSum / filled, TK), "মাসে গড় ব্যয়", "গড় ব্যয়", "ব্যয়"));
            if (low) put(p, side, rv(R.layout.tk_b_fill));
            else {
                put(p, R.id.tkb_right, keys);
                put(p, R.id.tkb_right, chart);
            }
            put(v, p);
            return v;
        }
        if (room >= t(53 + 17) + 60) put(v, big);
        put(v, keys);
        put(v, chart);
        return v;
    }

    // ================================================================ খরচের ক্যালেন্ডার

    private static final int[] HEAT = { R.drawable.tk_b_heat_0, R.drawable.tk_b_heat_1, R.drawable.tk_b_heat_2, R.drawable.tk_b_heat_3, R.drawable.tk_b_heat_4 };
    private static final int[] HEAT_NOW = { R.drawable.tk_b_heat_t0, R.drawable.tk_b_heat_t1, R.drawable.tk_b_heat_t2, R.drawable.tk_b_heat_t3, R.drawable.tk_b_heat_t4 };
    private static final int[] CELL = { R.id.tkc_0, R.id.tkc_1, R.id.tkc_2, R.id.tkc_3, R.id.tkc_4, R.id.tkc_5, R.id.tkc_6 };

    /** the month as a grid, weeks from Saturday; the darker a day, the more was spent on it */
    private RemoteViews calendar() {
        final String[] title = { "খরচের ক্যালেন্ডার", "ক্যালেন্ডার" };
        final String go = "p-cash";
        final int ic = R.drawable.tk_i_cal, dot = R.drawable.tk_b_dot_red;
        String away = away("days");
        if (away != null) return none(ic, dot, title, go, away, "minus");
        JSONObject days = b.part("days").optJSONObject("d");
        int[] now = TkBoard.date(b.today);
        int first = TkBoard.day(now[0], now[1], 1), n = TkBoard.daysIn(now[0], now[1]);
        double[] v = new double[n];
        double sum = 0;
        int most = -1, spentDays = 0;
        for (int i = 0; i < n; i++) {
            v[i] = spent(days, first + i);
            sum += v[i];
            if (v[i] > 0) {
                spentDays++;
                if (most < 0 || v[i] > v[most]) most = i;
            }
        }
        String month = TkBoard.MONTHS[now[1] - 1];
        if (brief()) return one(ic, dot, title, new String[] { month + " মাসের খরচ", "মাসের খরচ" }, TkBoard.forms(sum, TK), go, "minus");
        RemoteViews c = card(ic, dot, title, go, "minus");
        side(c, title, month, 1);
        // four shades by rank, so one very large day (the rent) does not make all the others look alike
        double[] sorted = new double[spentDays];
        for (int i = 0, k = 0; i < n; i++) if (v[i] > 0) sorted[k++] = v[i];
        Arrays.sort(sorted);
        int lead = Math.floorMod(TkBoard.dow(first) + 1, 7), weeks = (lead + n + 6) / 7;
        boolean beside = w >= Math.max(330, t(270)) && h < t(260);
        float room = bodyH() - t(16), cell = Math.max(20, t(14) + 3), across = (beside ? (w - 44) * 5 / 9 : w - 28) / 7 - 3;
        float under = beside || bodyH() < t(16) + weeks * (cell + 5) + t(24) ? 0 : t(24);
        int rows = clamp((int) ((room - under) / cell), 1, weeks), nowRow = (lead + now[2] - 1) / 7;
        // cells too narrow for the day's number keep their colour alone
        boolean nums = true;
        for (int i = 20; i <= n; i++) nums &= wide(TkBoard.bn(i), 10) <= across;
        // a low widget shows the last weeks up to this one
        int from = clamp(nowRow - rows + 1, 0, weeks - rows);
        RemoteViews names = dayNames(across + 3) ? rv(R.layout.tk_b_wnames) : null;
        List<RemoteViews> grid = new ArrayList<>();
        for (int r = from; r < from + rows; r++) {
            RemoteViews week = rv(R.layout.tk_b_week);
            for (int k = 0; k < 7; k++) {
                int i = r * 7 + k - lead;
                boolean in = i >= 0 && i < n;
                week.setTextViewText(CELL[k], in && nums ? TkBoard.bn(i + 1) : "");
                int at = in && v[i] > 0 ? 1 + Math.min(3, (int) Math.floor(rank(sorted, v[i]) * 4)) : 0;
                boolean today = in && first + i == b.today;
                week.setInt(CELL[k], "setBackgroundResource", !in || first + i > b.today ? R.drawable.tk_b_heat_no : today ? HEAT_NOW[at] : HEAT[at]);
                if (in && first + i <= b.today) week.setContentDescription(CELL[k], b.dayMonth(first + i) + ": " + (v[i] > 0 ? TkBoard.money(v[i], TK) : "খরচ নেই"));
            }
            grid.add(week);
        }
        int free = now[2] - countTo(v, now[2]);
        if (beside) {
            RemoteViews p = rv(R.layout.tk_b_panes_r);
            float col = (w - 44) * 4 / 9;
            put(p, R.id.tkb_left, big(fit(sum, TK, col, 17), pick(col, 12, month + " মাসের খরচ", "মাসের খরচ")));
            put(p, R.id.tkb_left, rv(R.layout.tk_b_fill));
            float left = bodyH() - t(53);
            if (left >= t(20)) put(p, R.id.tkb_left, fact(col, just(TkBoard.bn(free) + "টা"), "খরচ ছাড়া দিন", "খরচ নেই"));
            if (most >= 0 && left >= t(40)) put(p, R.id.tkb_left, fact(col, just(b.dayName(first + most)), "সবচেয়ে বেশি", "সর্বোচ্চ"));
            if (left >= t(60)) put(p, R.id.tkb_left, fact(col, TkBoard.forms(sum / now[2], TK), "দিনে গড়ে", "গড়ে"));
            put(p, R.id.tkb_right, names);
            for (RemoteViews g : grid) put(p, R.id.tkb_right, g);
            put(c, p);
            return c;
        }
        put(c, names);
        for (RemoteViews g : grid) put(c, g);
        if (under > 0) put(c, fact(w - 28, with("মোট ", TkBoard.forms(sum, TK), ""), "খরচ ছাড়া দিন " + TkBoard.bn(free) + "টা", ""));
        return c;
    }

    private static int countTo(double[] v, int n) {
        int c = 0;
        for (int i = 0; i < n && i < v.length; i++) if (v[i] > 0) c++;
        return c;
    }

    /** 0..1: how many of the amounts are smaller than this one */
    private static double rank(double[] sorted, double x) {
        int lo = 0;
        while (lo < sorted.length && sorted[lo] < x) lo++;
        return sorted.length < 2 ? 0.5 : (double) lo / sorted.length;
    }

    // ================================================================ মোট সম্পদ

    private RemoteViews hero(String title, String go) {
        RemoteViews v = rv(R.layout.tk_b_hero);
        v.setTextViewText(R.id.tkb_title, title);
        show(v, R.id.tkb_side, false);
        show(v, R.id.tkb_ref, false);
        v.setOnClickPendingIntent(android.R.id.background, open(go));
        v.removeAllViews(R.id.tkb_body);
        return v;
    }

    /** the short form of the total: see one() */
    private RemoteViews heroOne(String title, List<String> value, String go, boolean refresh) {
        if (!slim()) {
            RemoteViews v = hero(title, go), n = rv(R.layout.tk_b_big_hero);
            n.setTextViewText(R.id.tkb_n, pick(w - 30, 17, true, value));
            fill(v);
            put(v, n);
            fill(v);
            return v;
        }
        int[] s = share(value, refresh ? 1 : 0);
        if (thin() && s[1] == 0 && wide(value.get(s[0]), 15, true) > lineRoom(0)) return lone(R.layout.tk_b_lone_hero, value.get(s[0]), go);
        RemoteViews v = rv(thin() ? R.layout.tk_b_thin_hero : R.layout.tk_b_slim_hero);
        v.setImageViewResource(R.id.tkb_ic, R.drawable.tk_i_building);
        show(v, R.id.tkb_ref, s[1] > 0);
        if (s[1] > 0) v.setOnClickPendingIntent(R.id.tkb_ref, TkWidgetPrices.tap(ctx));
        lineText(v, new String[] { title }, value.get(s[0]), s[1]);
        v.setOnClickPendingIntent(android.R.id.background, open(go));
        return v;
    }

    private RemoteViews worth() {
        final String title = "মোট সম্পদ", go = "p-home";
        String away = away("worth");
        JSONObject o = away == null ? b.part("worth") : null;
        double was = TkBoard.num(o, "t");
        if (away != null || o.optInt("n", 0) == 0) {
            boolean hid = !b.why().isEmpty();
            if (brief()) return heroOne(title, just(hid ? HID : "—"), go, false);
            RemoteViews v = hero(title, go);
            state(v, R.layout.tk_b_state_hero, hid ? R.drawable.tk_i_lock : R.drawable.tk_i_building, away != null ? away : "এখনও কোনো সম্পদ নেই। কয়েন, স্টক বা সম্পদ যোগ করলে এখানে মোট মূল্য আসবে।");
            return v;
        }
        String cur = o.optString("cur", TK);
        double coin = TkBoard.num(o, "c"), tf = TkBoard.num(o, "f"), other = TkBoard.num(o, "a"), gain = TkBoard.num(o, "g"), base = TkBoard.num(o, "i"), total = was;
        long at = o.optLong("at", 0L);
        boolean priced = false;
        // newer prices, fetched while the app was closed, move the total with them
        if (coin > 0) {
            TkBoard.Market m = b.market("coin");
            if (m != null && cur.equals(m.cur)) {
                double d = m.value - m.was;
                coin += d;
                total += d;
                gain += d;
                at = Math.max(at, m.at);
                priced = true;
            }
        }
        if (tf > 0) {
            TkBoard.Market m = b.market("tf");
            if (m != null && cur.equals(m.cur)) {
                double d = m.value - m.was;
                tf += d;
                total += d;
                gain += d;
                at = Math.max(at, m.at);
                priced = true;
            }
        }
        if (brief()) return heroOne(title, TkBoard.forms(total, cur), go, priced);
        RemoteViews v = hero(title, go);
        show(v, R.id.tkb_ref, priced);
        if (priced) v.setOnClickPendingIntent(R.id.tkb_ref, TkWidgetPrices.tap(ctx));
        String when = priceTime(at);
        if (priced && w - 30 - 38 >= wide(title, 13) + wide(when, 11) + 8) say(v, R.id.tkb_side, when);
        boolean panes = roomy() && h < t(215);
        float room = h - 56, col = panes ? (w - 46) / 2 : w - 30;
        RemoteViews big = rv(R.layout.tk_b_big_hero);
        big.setTextViewText(R.id.tkb_n, fit(total, cur, col, 18));
        RemoteViews gains = gain(gain, base, cur, true, col);
        int kinds = (coin > 0 ? 1 : 0) + (tf > 0 ? 1 : 0) + (other > 0 ? 1 : 0);
        JSONArray pts = o.optJSONArray("pts");
        boolean line = pts != null && pts.length() >= 3;
        // what the total is made of: a bar in up to three colours, and the longest legend that fits under it
        double[] part = { coin, tf, other };
        double all = Math.max(1e-9, coin + tf + other);
        String[] keys = null;
        for (int form = 0; form < 3 && keys == null; form++) {
            String[] k = { "কয়েন", "স্টক", form == 2 ? "অন্য" : "অন্যান্য" };
            float sum = 0;
            for (int i = 0; i < 3; i++) {
                if (part[i] <= 0) continue;
                double pc = part[i] / all * 100;
                if (form == 0) k[i] += " " + TkBoard.pct(pc, pc < 10 ? 1 : 0).replace("+", "");
                sum += wide(k[i], 11) + 13 + 12;
            }
            if (sum <= w - 30) keys = k;
        }
        float foot = kinds > 1 && keys != null ? 20 + t(17) : 0, need = t(42) + 3 + t(18);
        // where the profit has no room under the total, it stands to its right, or stays away
        boolean split = foot > 0 && room >= need + foot, low = room < need;
        float sparkH = room - (split ? foot : 0) - (!panes ? need : low ? t(18) + 1 : 0) - 6;
        if (panes) {
            RemoteViews p = rv(R.layout.tk_b_panes);
            put(p, R.id.tkb_left, big);
            put(p, low ? R.id.tkb_right : R.id.tkb_left, gains);
            if (line && sparkH >= 24) put(p, R.id.tkb_right, spark(pts, total, was, col, sparkH, o.optString("r", "")));
            put(v, p);
        } else {
            put(v, big);
            if (!low) put(v, gains);
            if (line && sparkH >= 22) put(v, spark(pts, total, was, col, sparkH, o.optString("r", "")));
            else fill(v);
        }
        if (split) {
            RemoteViews s = rv(R.layout.tk_b_split), k = rv(R.layout.tk_b_hkeys);
            // one lies over the other: each is as long as itself and those before it
            level(s, R.id.tkz_1, coin / all);
            level(s, R.id.tkz_2, tf > 0 ? (coin + tf) / all : 0);
            level(s, R.id.tkz_3, other > 0 ? 1 : 0);
            int[] box = { R.id.tkz_k1, R.id.tkz_k2, R.id.tkz_k3 }, name = { R.id.tkz_t1, R.id.tkz_t2, R.id.tkz_t3 };
            for (int i = 0; i < 3; i++) {
                show(k, box[i], part[i] > 0);
                k.setTextViewText(name[i], keys[i]);
            }
            put(v, s);
            put(v, k);
        }
        return v;
    }

    /** when the prices are from, or what the refresh button is doing */
    private String priceTime(long at) {
        String f = b.fetching();
        if ("busy".equals(f)) return "দাম আনা হচ্ছে…";
        if ("fail".equals(f)) return "দাম আনা যায়নি";
        String s = b.moment(at);
        return s.isEmpty() ? "" : "দাম: " + s;
    }

    /** the line of the last days, as a small picture; it ends at the total written beside it. period: how long a time it shows, in words */
    private RemoteViews spark(JSONArray pts, double total, double was, float dpW, float dpH, String period) {
        boolean cap = !period.isEmpty() && dpH >= t(15) + 34;   // written under the line where there is room for both
        if (cap) dpH -= t(15);
        // one scale for both sides, or the dot at the end would be an oval
        float d = Math.min(Math.min(3f, ctx.getResources().getDisplayMetrics().density), Math.min(1100 / dpW, 420 / dpH));
        int pw = Math.max(40, Math.round(dpW * d)), ph = Math.max(16, Math.round(dpH * d)), n = pts.length();
        double[] y = new double[n];
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            y[i] = i == n - 1 && was > 0 ? total : pts.optDouble(i, 0);
            lo = Math.min(lo, y[i]);
            hi = Math.max(hi, y[i]);
        }
        float pad = 5 * d, wide = pw - 2 * pad, tall = ph - 2 * pad;
        double span = hi - lo;
        Path line = new Path(), area = new Path();
        float x0 = 0, y0 = 0;
        for (int i = 0; i < n; i++) {
            float x = pad + wide * i / (n - 1), yy = pad + (span > 0 ? (float) ((hi - y[i]) / span) : 0.5f) * tall;
            if (i == 0) {
                line.moveTo(x, yy);
                area.moveTo(x, ph);
                area.lineTo(x, yy);
            } else {
                float mid = (x0 + x) / 2;   // a soft curve that never goes past a value
                line.cubicTo(mid, y0, mid, yy, x, yy);
                area.cubicTo(mid, y0, mid, yy, x, yy);
            }
            x0 = x;
            y0 = yy;
        }
        area.lineTo(x0, ph);
        area.close();
        Bitmap bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, ph, 0x52FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawPath(area, p);
        p.setShader(null);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(line, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x0, y0, 4 * d, p);
        RemoteViews v = rv(cap ? R.layout.tk_b_spark_t : R.layout.tk_b_spark);
        v.setImageViewBitmap(R.id.tkb_spark, bmp);
        v.setContentDescription(R.id.tkb_spark, period.isEmpty() ? "মোট সম্পদের রেখাচিত্র" : "মোট সম্পদের রেখাচিত্র, " + period);
        if (cap) v.setTextViewText(R.id.tkb_cap, period);
        return v;
    }

    // ================================================================ কয়েন, TradFi স্টক

    /** no green and no red among them: those two say up and down here */
    private static final int[] AVATAR = { R.drawable.tk_b_dot_pink, R.drawable.tk_b_dot_amber, R.drawable.tk_b_dot_teal, R.drawable.tk_b_dot_blue, R.drawable.tk_b_dot_slate, R.drawable.tk_b_dot_violet };

    /** a symbol always has the same colour; mixed so that the well known ones differ from each other */
    private static int avatar(String sym) {
        int x = sym.hashCode() * 477705;
        return AVATAR[Math.floorMod(x ^ (x >>> 15), AVATAR.length)];
    }

    /** as many letters of a symbol as its round badge holds */
    private String badge(String sym) {
        int n = Math.min(4, sym.length());
        while (n > 1 && wide(sym.substring(0, n), 7, true) > 26) n--;
        return sym.substring(0, n);
    }

    /** how wide "quantity × price" of one of them is */
    private float quantity(TkBoard.Coin c, boolean coin, float sp) {
        return wide(TkBoard.qty(c.qty) + (c.price > 0 ? " × " + TkBoard.dollar(c.price, coin) : ""), sp);
    }

    /** how wide its amount is in this form, or its day's change where that is wider */
    private float amount(TkBoard.Market m, TkBoard.Coin c, int form) {
        List<String> f = TkBoard.forms(c.value, m.cur);
        return Math.max(wide(f.get(Math.min(form, f.size() - 1)), 13, true), c.hasDay ? wide(TkBoard.pct(c.day, 2), 11, true) : 0);
    }

    private RemoteViews market(String part, String[] title, int ic, int dot, String go, String add) {
        String away = away(part);
        if (away != null) return none(ic, dot, title, go, away, add);
        TkBoard.Market m = b.market(part);
        boolean coin = "coin".equals(part);
        if (m == null || m.rows.isEmpty()) return none(ic, dot, title, go, coin ? "এখনও কোনো কয়েন নেই। যোগ চিহ্নে চাপ দিয়ে লিখুন।" : "এখনও কোনো স্টক নেই। যোগ চিহ্নে চাপ দিয়ে লিখুন।", add);
        if (brief()) return one(ic, dot, title, title, TkBoard.forms(m.value, m.cur), go, "refresh");
        String[] keys = w >= 250 ? new String[] { "refresh", add } : new String[] { "refresh" };
        RemoteViews v = card(ic, dot, title, go, keys);
        String when = priceTime(m.at);
        boolean told = w - 28 - 34 - 38 * keys.length >= wide(title[0], 13, true) + wide(when, 11) + 8;
        if (told) side(v, title, when, keys.length);
        boolean narrow = slender(), panes = roomy() && h < t(250);
        float room = bodyH(), col = panes ? (w - 44) * 4 / 9 : w - 28;
        RemoteViews big = big(fit(m.value, m.cur, col, 17), ""), gains = gain(m.value - m.cost, m.cost, m.cur, false, col);
        List<RemoteViews> rows = new ArrayList<>();
        float rowW = panes ? (w - 44) * 5 / 9 : w - 28;
        boolean face = rowW >= 190, small = narrow;
        // all amounts in one form, the longest that has room beside every whole symbol; where not even the shortest has: symbol
        // and day's change alone
        int form = 0;
        float free = rowW - (face ? 41 : 0) - 9;
        for (int i = 0; i < m.rows.size() && i < room / 40 && !small; i++) {
            TkBoard.Coin c = m.rows.get(i);
            List<String> f = TkBoard.forms(c.value, m.cur);
            float left = free - wide(c.sym, 13, true);
            while (form < 5 && wide(f.get(Math.min(form, f.size() - 1)), 13, true) > left) form++;
            small = form == 5;
        }
        // quantity and price, or the price alone, but the same for all of them
        boolean both = true, alone = true;
        for (int i = 0; i < m.rows.size() && i < room / 40 && !small; i++) {
            TkBoard.Coin c = m.rows.get(i);
            float left = free - amount(m, c, form);
            both &= quantity(c, coin, 11) <= left;
            alone &= c.price <= 0 || wide(TkBoard.dollar(c.price, coin), 11) <= left;
        }
        for (TkBoard.Coin c : m.rows) {
            int way = !c.hasDay || Math.abs(c.day) < 0.005 ? 0 : c.day > 0 ? 1 : -1;
            String day = c.hasDay ? TkBoard.pct(c.day, 2) : "";
            if (small) {
                RemoteViews x = rv(way > 0 ? R.layout.tk_b_mkts_up : way < 0 ? R.layout.tk_b_mkts_down : R.layout.tk_b_mkts_flat);
                x.setTextViewText(R.id.tkm_s, c.sym);
                x.setTextViewText(R.id.tkm_c, day.isEmpty() ? fit(c.value, m.cur, rowW - 6 - Math.min(rowW * 0.4f, wide(c.sym, 12, true)), 12) : day);
                rows.add(x);
                continue;
            }
            RemoteViews x = rv(way > 0 ? R.layout.tk_b_mkt_up : way < 0 ? R.layout.tk_b_mkt_down : R.layout.tk_b_mkt_flat);
            show(x, R.id.tkm_a, face);
            x.setTextViewText(R.id.tkm_a, badge(c.sym));
            x.setInt(R.id.tkm_a, "setBackgroundResource", avatar(c.sym));
            x.setTextViewText(R.id.tkm_s, c.sym);
            List<String> f = TkBoard.forms(c.value, m.cur);
            String qty = TkBoard.qty(c.qty), price = c.price > 0 ? TkBoard.dollar(c.price, coin) : "", value = f.get(Math.min(form, f.size() - 1));
            String under = !day.isEmpty() ? day : c.live || rowW < 230 ? "" : "নিজে দেওয়া দাম";
            // or nothing: never half a number
            float left = free - Math.max(wide(value, 13, true), wide(under, 11, true));
            say(x, R.id.tkm_q, price.isEmpty() ? pick(left, 11, qty, "") : pick(left, 11, both ? qty + " × " + price : alone ? price : "", ""));
            x.setTextViewText(R.id.tkm_v, value);
            say(x, R.id.tkm_c, under);
            rows.add(x);
        }
        float each = small ? Math.max(26, t(21)) : Math.max(42, t(38));
        if (panes) {
            RemoteViews p = rv(R.layout.tk_b_panes_r);
            float left = room - t(37 + 18) - 4;
            put(p, R.id.tkb_left, big);
            if (left >= -2) put(p, R.id.tkb_left, gains);
            put(p, R.id.tkb_left, rv(R.layout.tk_b_fill));
            if (left >= t(20)) put(p, R.id.tkb_left, fact(col, TkBoard.forms(m.cost, m.cur), "বিনিয়োগ", "কেনা"));
            if (left >= t(40)) put(p, R.id.tkb_left, fact(col, just(TkBoard.bn(m.n) + "টা"), coin ? "কয়েন" : "স্টক"));
            if (!told && left >= t(60)) put(p, R.id.tkb_left, fact(when, ""));
            for (int i = 0; i < Math.min(rows.size(), Math.max(1, (int) ((room + 3) / each))); i++) put(p, R.id.tkb_right, rows.get(i));
            put(v, p);
            return v;
        }
        put(v, big);
        if (room >= t(37 + 18) + 4) put(v, gains);
        float left = room - t(37 + 18) - 4 - (narrow ? 0 : 11);
        if (left >= each - 3) {
            if (!narrow) put(v, rv(R.layout.tk_b_rule));
            list(v, rows, each, left);
        } else fill(v);
        return v;
    }

    // ================================================================ পাবো-দিবো

    private RemoteViews half(boolean in, boolean stacked, double sum, int people, float room, boolean who) {
        RemoteViews v = rv(in ? (stacked ? R.layout.tk_b_halfv_in : R.layout.tk_b_half_in) : (stacked ? R.layout.tk_b_halfv_out : R.layout.tk_b_half_out));
        String n = TkBoard.bn(people) + " জন";
        v.setTextViewText(R.id.tkh_l, in ? "আমি পাবো" : "আমি দিবো");
        v.setTextViewText(R.id.tkh_v, fit(sum, TK, room, 13));
        say(v, R.id.tkh_s, !who ? "" : people > 0 ? pick(room, 11, n + (in ? "ের কাছে" : "কে"), n) : "কেউ নেই");
        return v;
    }

    private RemoteViews debts() {
        final String[] title = { "পাবো-দিবো" };
        final String go = "p-debts";
        final int ic = R.drawable.tk_i_swap, dot = R.drawable.tk_b_dot_amber;
        String away = away("debt");
        if (away != null) return none(ic, dot, title, go, away, "debt");
        JSONObject o = b.part("debt");
        double get = TkBoard.num(o, "g"), give = TkBoard.num(o, "v");
        int ng = o.optInt("ng", 0), nv = o.optInt("nv", 0);
        List<JSONObject> rows = TkBoard.rows(o, "rows");
        if (ng + nv == 0) return none(ic, dot, title, go, "কারও সাথে কোনো পাওনা-দেনা নেই", "debt");
        float room = bodyH();
        // two boxes need this much; with less there is room for the larger of the two alone
        if (brief() || slender() && room / 2 - 8 < t(41)) {
            boolean in = get >= give;
            return one(ic, dot, title, new String[] { in ? "আমি পাবো" : "আমি দিবো" }, TkBoard.forms(in ? get : give, TK), go, "debt");
        }
        // those with a day to pay back come first, the earliest on top
        rows.sort((x, y) -> {
            int a = TkBoard.day(x.optString("d")), c = TkBoard.day(y.optString("d"));
            if (a != c) return a == Integer.MIN_VALUE ? 1 : c == Integer.MIN_VALUE ? -1 : Integer.compare(a, c);
            return Double.compare(Math.abs(TkBoard.num(y, "v")), Math.abs(TkBoard.num(x, "v")));
        });
        RemoteViews v = card(ic, dot, title, go, "debt");
        if (slender()) {
            for (int i = 0; i < 2; i++) {
                RemoteViews c = rv(R.layout.tk_b_cells);
                c.addView(R.id.tkb_cells, half(i == 0, true, i == 0 ? get : give, i == 0 ? ng : nv, w - 58, room / 2 - 8 >= t(60)));
                put(v, c);
            }
            return v;
        }
        float each = Math.max(40, t(37)), halves = 19 + t(63);
        boolean people = room >= halves + each && !rows.isEmpty();
        // the next one due, when a line fits under the two boxes
        JSONObject next = people || rows.isEmpty() ? null : rows.get(0);
        int soon = next == null ? Integer.MIN_VALUE : TkBoard.day(next.optString("d"));
        boolean cap = soon != Integer.MIN_VALUE && room >= halves + t(17);
        RemoteViews c = rv(people ? R.layout.tk_b_cells_f : R.layout.tk_b_cells);
        boolean who = people || cap || room >= halves;
        c.addView(R.id.tkb_cells, half(true, false, get, ng, w / 2 - 47, who));
        c.addView(R.id.tkb_cells, half(false, false, give, nv, w / 2 - 47, who));
        put(v, c);
        if (!people) {
            if (cap) {
                RemoteViews line = rv(R.layout.tk_b_cap);
                line.setTextViewText(R.id.tkb_cap, "সবার আগে: " + next.optString("n") + ", " + b.dueIn(soon));
                put(v, line);
            }
            return v;
        }
        List<RemoteViews> out = new ArrayList<>();
        for (JSONObject r : rows) {
            double val = TkBoard.num(r, "v");
            RemoteViews x = rv(val >= 0 ? R.layout.tk_b_person_in : R.layout.tk_b_person_out);
            String name = r.optString("n");
            x.setTextViewText(R.id.tkq_a, first(name));
            x.setTextViewText(R.id.tkq_t, name);
            int due = TkBoard.day(r.optString("d"));
            boolean dated = due != Integer.MIN_VALUE, late = dated && due < b.today;
            String sum = fit(Math.abs(val), TK, 110, 13), when = !dated ? (val >= 0 ? "পাবো" : "দিবো") : late ? b.dueIn(due) + " হয়েছে" : "ফেরত " + (due - b.today <= 14 ? b.dueIn(due) : b.dayMonth(due));
            x.setTextViewText(late ? R.id.tkq_l : R.id.tkq_m, late ? pick(w - 28 - 45 - wide(sum, 13, true), 11, when, b.dueIn(due), "পার") : when);
            show(x, R.id.tkq_m, !late);
            show(x, R.id.tkq_l, late);
            x.setTextViewText(R.id.tkq_v, sum);
            out.add(x);
        }
        list(v, out, each, room - halves);
        return v;
    }

    /** the first letter of a name, with the vowel sign that belongs to it */
    static String first(String name) {
        String s = name.trim();
        if (s.isEmpty()) return "?";
        int end = Character.charCount(s.codePointAt(0));
        while (end < s.length()) {
            int c = s.codePointAt(end), type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK && c != 0x09CD || type == Character.COMBINING_SPACING_MARK) end += Character.charCount(c);
            else break;
        }
        return s.substring(0, end);
    }

    // ================================================================ কিস্তি

    private RemoteViews loans() {
        final String[] title = { "কিস্তি" };
        final String go = "p-loans";
        final int ic = R.drawable.tk_i_building, dot = R.drawable.tk_b_dot_slate;
        String away = away("loan");
        if (away != null) return none(ic, dot, title, go, away);
        List<JSONObject> rows = TkBoard.rows(b.part("loan"), "rows");
        if (rows.isEmpty()) return none(ic, dot, title, go, "কোনো কিস্তি বাকি নেই");
        rows.sort((x, y) -> Integer.compare(TkBoard.day(x.optString("d")), TkBoard.day(y.optString("d"))));
        JSONObject r = rows.get(0);
        int due = TkBoard.day(r.optString("d"));
        boolean gave = r.optInt("g", 0) == 1, late = due < b.today;
        String soon = b.dueIn(due), when = late ? soon + " হয়েছে" : soon;
        if (brief()) return one(ic, dot, title, new String[] { (gave ? "পাবো: " : "কিস্তি: ") + when, soon }, TkBoard.forms(TkBoard.num(r, "a"), TK), go);
        RemoteViews v = card(ic, dot, title, go);
        boolean small = slender();
        RemoteViews x = rv(small ? R.layout.tk_b_dues : R.layout.tk_b_due);
        int[] d = TkBoard.date(due);
        x.setTextViewText(R.id.tkv_m, TkBoard.MON[d[1] - 1]);
        x.setTextViewText(R.id.tkv_d, TkBoard.bn(d[2]));
        float text = w - 28 - (small ? 56 : 70);
        x.setTextViewText(late ? R.id.tkv_l : R.id.tkv_w, pick(text, small ? 12 : 13, true, Arrays.asList(when, soon, late ? "পার" : TkBoard.bn(due - b.today) + " দিন")));
        show(x, R.id.tkv_w, !late);
        show(x, R.id.tkv_l, late);
        x.setTextViewText(R.id.tkv_v, fit(TkBoard.num(r, "a"), TK, text, 12));
        boolean named = !small && bodyH() >= 4 + t(61);
        if (!named) side(v, title, r.optString("n"), 0);
        if (!small) say(x, R.id.tkv_t, named ? r.optString("n") + (gave ? " (আমি পাবো)" : "") : "");
        put(v, x);
        float room = bodyH() - (small ? 6 + t(46) : named ? 5 + t(61) : 9 + t(50));
        int paid = r.optInt("p", 0), all = Math.max(1, r.optInt("t", 1));
        RemoteViews meter = rv(R.layout.tk_b_meter);
        level(meter, R.id.tkp_b, paid > 0 ? Math.max(0.03, (double) paid / all) : 0);
        String done = TkBoard.bn(paid) + "/" + TkBoard.bn(all) + (small ? "" : " কিস্তি শোধ");
        meter.setTextViewText(R.id.tkp_t, done);
        meter.setTextViewText(R.id.tkp_v, tag("বাকি ", TkBoard.num(r, "l"), "", w - 28 - wide(done, 11) - 7, 11));
        if (room >= 17 + t(16)) {
            put(v, meter);
            room -= 17 + t(17);
        }
        List<RemoteViews> out = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            JSONObject q = rows.get(i);
            RemoteViews y = rv(R.layout.tk_b_loan);
            int day = TkBoard.day(q.optString("d"));
            boolean past = day < b.today;
            y.setTextViewText(R.id.tkr_t, q.optString("n"));
            String sum = fit(TkBoard.num(q, "a"), TK, small ? 64 : 110, 13);
            float left = w - 28 - (small ? 0 : 37) - 8 - wide(sum, 13, true);
            y.setTextViewText(past ? R.id.tkr_l : R.id.tkr_m, past ? pick(left, 11, b.dueIn(day) + " হয়েছে", b.dueIn(day), "পার") : pick(left, 11, b.dayName(day) + (day - b.today > 1 ? ", " + b.dueIn(day) : ""), b.dayName(day)));
            show(y, R.id.tkr_m, !past);
            show(y, R.id.tkr_l, past);
            show(y, R.id.tkr_ic, !small);
            y.setTextViewText(R.id.tkr_v, sum);
            out.add(y);
        }
        float each = Math.max(38, t(36));
        if (!out.isEmpty() && room >= each + 11) {
            put(v, rv(R.layout.tk_b_rule));
            list(v, out, each, room - 11);
        } else fill(v);
        return v;
    }

    // ================================================================ সঞ্চয় লক্ষ্য

    /** the colour a person chose for a saving or a wallet (c1..c8 on the page) */
    private static final String[] TONE = { "green", "teal", "red", "amber", "slate", "blue", "violet", "pink" };
    private static final int[] RING = { R.drawable.tk_b_ring_green, R.drawable.tk_b_ring_teal, R.drawable.tk_b_ring_red, R.drawable.tk_b_ring_amber, R.drawable.tk_b_ring_slate, R.drawable.tk_b_ring_blue, R.drawable.tk_b_ring_violet, R.drawable.tk_b_ring_pink };
    private static final int[] WAL = { R.layout.tk_b_wal_green, R.layout.tk_b_wal_teal, R.layout.tk_b_wal_red, R.layout.tk_b_wal_amber, R.layout.tk_b_wal_slate, R.layout.tk_b_wal_blue, R.layout.tk_b_wal_violet, R.layout.tk_b_wal_pink };

    private RemoteViews savings() {
        final String[] title = { "সঞ্চয় লক্ষ্য", "সঞ্চয়" };
        final String go = "p-savings";
        final int ic = R.drawable.tk_i_spark, dot = R.drawable.tk_b_dot_green;
        String away = away("save");
        if (away != null) return none(ic, dot, title, go, away);
        JSONObject o = b.part("save");
        List<JSONObject> rows = TkBoard.rows(o, "rows");
        if (rows.isEmpty()) return none(ic, dot, title, go, "কোনো সঞ্চয়ের খাত নেই। চাপ দিয়ে একটা বানান।");
        double sum = TkBoard.num(o, "h");
        if (brief()) return one(ic, dot, title, new String[] { "মোট সঞ্চয়" }, TkBoard.forms(sum, TK), go);
        RemoteViews v = card(ic, dot, title, go);
        side(v, title, "মোট " + fit(sum, TK, 110, 11), 0);
        float room = bodyH();
        // the amount stands under each ring where there is height for it
        boolean sums = room >= 71 + t(34);
        float tall = 71 + t(sums ? 35 : 18), bar = Math.max(38, t(32));
        int many = rows.size(), beside = w >= 500 && many > 1 ? 2 : 1, high = (many + beside - 1) / beside;
        int ringCols = Math.min(many, clamp((int) ((w - 28) / Math.max(88, t(80))), 1, 5)), ringLines = Math.max(1, (int) ((room + 6) / tall));
        if (room < 71 + t(17) || slender() && ringCols * ringLines < Math.min(many, (int) ((room + 3) / bar))) {
            // too low for rings, or so narrow that bars show more of them
            List<RemoteViews> out = new ArrayList<>();
            for (JSONObject r : rows) {
                double have = TkBoard.num(r, "h"), goal = TkBoard.num(r, "t");
                RemoteViews x = rv(R.layout.tk_b_bar_ok);
                x.setTextViewText(R.id.tkp_t, r.optString("n"));
                x.setTextViewText(R.id.tkp_v, goal > 0 ? percent(have / goal) : fit(have, TK, 100, 12));
                level(x, R.id.tkp_b, goal > 0 ? have / goal : 1);
                out.add(x);
            }
            list(v, out, bar, room);
            return v;
        }
        // room for all of them with everything about each beside its ring; else rings side by side, large ones where they all fit
        if (!slender() && room >= high * Math.max(90, t(58))) return rings(v, rows, R.layout.tk_b_ring_big, beside, high, true);
        int cols = clamp((int) ((w - 28) / Math.max(112, t(92))), 1, 6), lines = (int) ((room + 6) / (100 + t(38)));
        if (cols * lines >= many) return rings(v, rows, R.layout.tk_b_ring_l, Math.min(cols, many), lines, true);
        return rings(v, rows, R.layout.tk_b_ring, ringCols, ringLines, sums);
    }

    private RemoteViews rings(RemoteViews v, List<JSONObject> rows, int layout, int cols, int lines, boolean sums) {
        float room = (w - 28) / cols - (layout == R.layout.tk_b_ring_big ? 104 : 8);
        for (int r = 0; r < lines && r * cols < rows.size(); r++) {
            RemoteViews c = rv(R.layout.tk_b_cells);
            for (int i = r * cols; i < (r + 1) * cols; i++) put(c, R.id.tkb_cells, i < rows.size() ? ring(rows.get(i), layout, sums, room) : rv(R.layout.tk_b_blank));   // the blank ones keep the columns in line
            put(v, c);
        }
        return v;
    }

    private static String percent(double part) {
        return TkBoard.pct(Math.floor(Math.max(0, Math.min(9.99, part)) * 100 + 1e-6), 0).replace("+", "");   // (0.29 * 100 is a hair under 29)
    }

    private RemoteViews ring(JSONObject r, int layout, boolean sums, float room) {
        double have = TkBoard.num(r, "h"), goal = TkBoard.num(r, "t");
        RemoteViews x = rv(layout);
        x.setImageViewResource(R.id.tkn_r, RING[clamp(r.optInt("c", 0), 0, RING.length - 1)]);
        level(x, R.id.tkn_r, goal > 0 ? have / goal : have > 0 ? 1 : 0);
        x.setTextViewText(R.id.tkn_p, goal > 0 ? percent(have / goal) : "—");
        x.setTextViewText(R.id.tkn_t, r.optString("n"));
        if (layout != R.layout.tk_b_ring_big) {
            say(x, R.id.tkn_m, sums ? fit(have, TK, room, 12) : "");
            return x;
        }
        x.setTextViewText(R.id.tkn_m, tag("জমা ", have, "", room, 12));
        int day = TkBoard.day(r.optString("d"));
        List<String> need = TkBoard.forms(goal - have, TK);
        String more = "আরও " + need.get(0) + " লাগবে", until = day > b.today ? ", " + b.dayMonth(day) + " পর্যন্ত" : "";
        say(x, R.id.tkn_x, goal <= 0 ? "" : have >= goal ? pick(room, 12, "লক্ষ্য পূরণ হয়েছে", "পূরণ হয়েছে") : pick(room, 12, more + until, more, "আরও " + need.get(0), "আরও " + need.get(need.size() - 1), need.get(need.size() - 1)));
        return x;
    }

    // ================================================================ ওয়ালেট

    private static int walletIcon(String kind) {
        switch (kind) {
            case "bank": return R.drawable.tk_i_building;
            case "mobile": return R.drawable.tk_i_phone;
            case "card": return R.drawable.tk_i_card;
            case "cash": return R.drawable.tk_i_wallet;
            default: return R.drawable.tk_i_coins;
        }
    }

    private RemoteViews wallets() {
        final String[] title = { "ওয়ালেট" };
        final String go = "p-wallets";
        final int ic = R.drawable.tk_i_wallet, dot = R.drawable.tk_b_dot_teal;
        String away = away("wall");
        if (away != null) return none(ic, dot, title, go, away);
        JSONObject o = b.part("wall");
        List<JSONObject> rows = TkBoard.rows(o, "rows");
        if (rows.isEmpty()) return none(ic, dot, title, go, "কোনো ওয়ালেট নেই। চাপ দিয়ে একটা যোগ করুন।");
        double total = TkBoard.num(o, "t");
        if (brief()) return one(ic, dot, title, new String[] { "সব মিলিয়ে" }, TkBoard.forms(total, TK), go);
        RemoteViews v = card(ic, dot, title, go);
        float room = bodyH();
        boolean small = slender();
        if (small || h >= t(230)) {
            put(v, big(fit(total, TK, w - 28, 17), "সব ওয়ালেট মিলিয়ে"));
            room -= t(53);
        } else side(v, title, "মোট " + fit(total, TK, 120, 11), 0);
        if (small) {
            // too narrow for boxes: names and amounts
            List<RemoteViews> out = new ArrayList<>();
            for (JSONObject r : rows) {
                RemoteViews x = rv(R.layout.tk_b_item);
                x.setTextViewText(R.id.tkr_t, r.optString("n"));
                x.setTextViewText(R.id.tkr_v, fit(TkBoard.num(r, "v"), TK, (w - 28) * 0.55f, 12));
                out.add(x);
            }
            if (room >= t(20)) list(v, out, t(21), room);
            else fill(v);
            return v;
        }
        int cols = clamp((int) ((w - 28) / Math.max(136, t(120))), 2, 5), lines = Math.max(1, (int) ((room + 4) / (14 + t(41))));
        // a few on a large card: two lines of them fill it better than one
        if (lines > 1 && cols > 2 && rows.size() > 2 && rows.size() <= cols) cols = (rows.size() + 1) / 2;
        int need = (rows.size() + cols - 1) / cols;
        boolean full = need >= lines;
        lines = Math.min(lines, need);
        float each = room / lines;
        for (int r = 0; r < lines; r++) {
            RemoteViews c = rv(full ? R.layout.tk_b_cells : each >= 110 ? R.layout.tk_b_cells_l : each >= 86 ? R.layout.tk_b_cells_m : R.layout.tk_b_cells_s);
            for (int i = r * cols; i < (r + 1) * cols; i++) {
                if (i >= rows.size()) {
                    c.addView(R.id.tkb_cells, rv(R.layout.tk_b_blank));
                    continue;
                }
                JSONObject q = rows.get(i);
                RemoteViews x = rv(WAL[clamp(q.optInt("c", 0), 0, WAL.length - 1)]);
                x.setImageViewResource(R.id.tkw_i, walletIcon(q.optString("k")));
                x.setTextViewText(R.id.tkw_t, q.optString("n"));
                x.setTextViewText(R.id.tkw_v, fit(TkBoard.num(q, "v"), TK, (w - 28) / cols - 28, 12));
                c.addView(R.id.tkb_cells, x);
            }
            put(v, c);
        }
        if (!full) fill(v);
        return v;
    }

    // ================================================================ লক্ষ্য ও অ্যালার্ম

    private RemoteViews targets() {
        final String[] title = { "লক্ষ্য ও অ্যালার্ম", "লক্ষ্য" };
        final String go = "p-targets";
        final int ic = R.drawable.tk_i_target, dot = R.drawable.tk_b_dot_pink;
        String away = away("goal");
        if (away != null) return none(ic, dot, title, go, away);
        JSONObject o = b.part("goal");
        List<JSONObject> rows = b.goals();
        if (rows.isEmpty()) return none(ic, dot, title, go, "কোনো লক্ষ্য বা অ্যালার্ম চালু নেই");
        JSONObject near = rows.get(0);
        if (brief()) {
            String p = goalPart(near);
            return one(ic, dot, title, new String[] { near.optString("t") }, p.endsWith("%") ? Arrays.asList(p + " পৌঁছেছে", p) : just(p), go);
        }
        RemoteViews v = card(ic, dot, title, go);
        side(v, title, TkBoard.bn(o.optInt("n", rows.size())) + "টা চালু", 0);
        boolean notes = bodyH() >= t(50);
        List<RemoteViews> out = new ArrayList<>();
        for (JSONObject r : rows) {
            RemoteViews x = rv(R.layout.tk_b_goal);
            boolean bar = r.has("p");
            x.setTextViewText(R.id.tkt_t, r.optString("t"));
            x.setTextViewText(R.id.tkt_p, goalPart(r));
            show(x, R.id.tkt_f, bar);
            if (bar) level(x, R.id.tkt_b, TkBoard.num(r, "p") / 100);
            String note = r.optString("n");
            say(x, R.id.tkt_m, notes ? (note.isEmpty() ? r.optString("s") : note) : "");
            out.add(x);
        }
        list(v, out, Math.max(46, t(45)), bodyH());
        return v;
    }

    /** an alarm for a day instead of a price */
    /** how far a target has come: ৮৭%, পৌঁছেছে, or the day of an alarm by date */
    private String goalPart(JSONObject r) {
        double p = TkBoard.num(r, "p");
        if (r.has("p")) return p >= 100 ? "পৌঁছেছে" : percent(p / 100);
        int day = TkBoard.day(r.optString("d"));
        return day == Integer.MIN_VALUE ? "চালু" : b.dueIn(day);
    }

    // ================================================================ নোট ও টাস্ক

    private RemoteViews notes() {
        final String title = pick(w - 28 - 38, 13, true, Arrays.asList("নোট ও টাস্ক", "নোট")), go = "p-notes";
        String away = away("note");
        JSONObject o = away == null ? b.part("note") : null;
        List<JSONObject> tasks = TkBoard.rows(o, "tasks"), notes = TkBoard.rows(o, "notes");
        boolean hid = !b.why().isEmpty();
        if (slim()) {
            // words, not an amount: they end in … where the room ends
            String s = hid ? "••••" : away != null ? "—" : !tasks.isEmpty() ? tasks.get(0).optString("t") : !notes.isEmpty() ? noteName(notes.get(0)) : "কিছু লেখা নেই";
            String[] name = { title }, label = { !hid && !tasks.isEmpty() ? "বাকি টাস্ক " + TkBoard.bn(o.optInt("nt", tasks.size())) + "টা" : title };
            if (thin()) return one(R.drawable.tk_i_pencil, R.drawable.tk_b_dot_amber, name, new String[] { s }, just(""), go, "note");
            return one(R.drawable.tk_i_pencil, R.drawable.tk_b_dot_amber, name, label, just(cut(s, lineRoom(w >= 150 ? 1 : 0) - (w >= 250 ? 44 : 0), 13)), go, "note");
        }
        RemoteViews v = rv(R.layout.tk_b_paper);
        v.setTextViewText(R.id.tkb_title, title);
        show(v, R.id.tkb_ic, w - 28 - 38 - 34 >= wide(title, 13, true));
        show(v, R.id.tkb_side, false);
        show(v, R.id.tkb_plus, true);
        v.setOnClickPendingIntent(R.id.tkb_plus, open("note"));
        v.setContentDescription(R.id.tkb_plus, "নতুন নোট লিখুন");
        v.setOnClickPendingIntent(android.R.id.background, open(go));
        v.removeAllViews(R.id.tkb_body);
        if (away != null || tasks.isEmpty() && notes.isEmpty()) {
            state(v, R.layout.tk_b_state_paper, hid ? R.drawable.tk_i_lock : R.drawable.tk_i_pencil, away != null ? away : "কোনো নোট বা বাকি টাস্ক নেই। যোগ চিহ্নে চাপ দিয়ে লিখুন।");
            return v;
        }
        float left = bodyH(), rowH = Math.max(28, t(24)), noteH = t(20) + 4;
        // at least one note stays in sight when there are both
        int shown = 0, most = notes.isEmpty() ? 99 : Math.max(1, (int) ((left - noteH - t(18) - 6) / rowH));
        for (JSONObject r : tasks) {
            if (left < rowH - 2 || shown >= most) break;
            RemoteViews x = rv(R.layout.tk_b_task);
            x.setTextViewText(R.id.tko_t, r.optString("t"));
            String d = r.optString("d");
            int day = TkBoard.day(d);
            boolean dated = day != Integer.MIN_VALUE, late = dated && late(d, day);
            String when = !dated ? "" : day == b.today ? clock(d, w >= 230) : late ? (w >= 230 ? b.dueIn(day) : "পার") : w >= 230 ? b.dayName(day) : day - b.today < 8 ? TkBoard.bn(day - b.today) + " দিন" : b.dayMonth(day);
            // on a narrow one the words come first: the time stays when it does not shorten them
            if (w < 200 && !late && 23 + wide(r.optString("t"), 13) + 6 + wide(when, 11) > w - 28 || 23 + t(45) + 6 + wide(when, 11, true) > w - 28) when = "";
            say(x, late ? R.id.tko_l : R.id.tko_d, when);
            show(x, late ? R.id.tko_d : R.id.tko_l, false);
            put(v, x);
            left -= rowH;
            shown++;
        }
        if (shown > 0 && !notes.isEmpty() && left >= noteH + 6) {
            put(v, rv(R.layout.tk_b_pline));
            left -= 6;
        }
        for (JSONObject r : notes) {
            String name = noteName(r), body = r.optString("b").trim();
            if (body.equals(name)) body = "";
            if (left < noteH - 2) break;
            int lines = body.isEmpty() ? 0 : Math.min(2, (int) ((left - noteH + 3) / t(18)));
            RemoteViews x = rv(R.layout.tk_b_note);
            x.setTextViewText(R.id.tko_t, name);
            say(x, R.id.tko_b, lines > 0 ? body : "");
            if (lines > 0) x.setInt(R.id.tko_b, "setMaxLines", lines);
            put(v, x);
            left -= noteH + (lines > 0 ? Math.min(lines, 1 + (int) (wide(body, 12) / (w - 28))) * t(18) : 0);
        }
        return v;
    }

    private static String noteName(JSONObject r) {
        String t = r.optString("t").trim(), b = r.optString("b").trim();
        return t.isEmpty() ? b : t;
    }

    /** the hour of a task for today: সন্ধ্যা ৭:০০, or 7:00 when it is narrow */
    private static String clock(String d, boolean words) {
        if (!d.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}.*")) return "আজ";
        int hh = Integer.parseInt(d.substring(11, 13)), mm = Integer.parseInt(d.substring(14, 16));
        String s = TkBoard.time(hh, mm);
        return words ? s : s.substring(s.indexOf(' ') + 1);
    }

    private boolean late(String d, int day) {
        if (day != b.today) return day < b.today;
        if (!d.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}.*")) return false;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(b.now);
        return Integer.parseInt(d.substring(11, 13)) * 60 + Integer.parseInt(d.substring(14, 16)) < c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
    }
}
