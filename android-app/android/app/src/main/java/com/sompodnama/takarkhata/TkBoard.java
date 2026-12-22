package com.sompodnama.takarkhata;

import android.content.Context;
import android.content.SharedPreferences;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What the home screen widgets (TkWidgets) know. The page works the figures out and hands them over in parts
 * (TkWidgetPlugin.board); each part is kept on its own, so one that was not sent this time stays as it was. While the
 * PIN lock or the privacy mode hides the figures, nothing is kept here but the reason.
 * Also the ways to write money, dates and days in Bangla, the same as the page writes them.
 */
final class TkBoard {

    static final String PREFS = "tk_board";
    /** every part there is; anything else the page may send is left alone */
    static final String[] PARTS = { "days", "cats", "buds", "mons", "last", "debt", "loan", "save", "wall", "goal", "note", "worth", "coin", "tf" };
    private static final int MAX_PART = 24000;

    private final SharedPreferences p;
    /** today, as a number of days since 1970 in the phone's own time */
    final int today;
    final long now;

    TkBoard(Context ctx) {
        p = prefs(ctx);
        now = System.currentTimeMillis();
        today = dayOf(now);
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- what the page sent ----

    /** Keeps the parts the page sent (null takes one away) and says which ones; with a reason to hide, all of them go. */
    static Set<String> save(Context ctx, JSONObject parts, String hide) {
        Set<String> changed = new HashSet<>();
        SharedPreferences p = prefs(ctx);
        SharedPreferences.Editor e = p.edit();
        String was = p.getString("why", "");
        if (hide != null && !hide.isEmpty()) {
            e.clear().putString("why", hide).apply();
            for (String n : PARTS) changed.add(n);
            return changed;
        }
        if (!was.isEmpty()) {
            e.remove("why");
            for (String n : PARTS) changed.add(n);
        }
        if (parts != null) {
            for (String n : PARTS) {
                if (!parts.has(n)) continue;
                JSONObject o = parts.optJSONObject(n);
                String s = o == null ? "" : o.toString();
                if (s.isEmpty() || s.length() > MAX_PART) e.remove("p_" + n);
                else e.putString("p_" + n, s);
                changed.add(n);
            }
        }
        e.apply();
        return changed;
    }

    /** "pin" or "privacy" while the figures are hidden, else "" */
    String why() {
        return p.getString("why", "");
    }

    /** a part as the page sent it, or null when it never came */
    JSONObject part(String name) {
        String s = p.getString("p_" + name, "");
        if (s.isEmpty()) return null;
        try {
            return new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    static List<JSONObject> rows(JSONObject o, String key) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray a = o == null ? null : o.optJSONArray(key);
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject x = a.optJSONObject(i);
            if (x != null) out.add(x);
        }
        return out;
    }

    static double num(JSONObject o, String key) {
        double v = o == null ? 0 : o.optDouble(key, 0);
        return Double.isNaN(v) || Double.isInfinite(v) ? 0 : v;
    }

    // ---- coins and stocks, with the prices fetched while the app was closed ----

    static final class Coin {
        String sym = "", name = "";
        double qty, cost, price, value, day;
        boolean live, hasDay;
        JSONObject from;
    }

    static final class Market {
        String cur = "BDT";
        double value, cost;
        /** what the page counted, before newer prices */
        double was;
        long at;
        final List<Coin> rows = new ArrayList<>();
        int n;
    }

    /** the coins ("coin") or stocks ("tf"); null when that part never came */
    Market market(String part) {
        JSONObject o = part(part);
        if (o == null) return null;
        Market m = new Market();
        m.cur = o.optString("cur", "BDT");
        m.at = o.optLong("at", 0L);
        double rate = num(o, "rate");
        JSONObject px = prices();
        long pxAt = px.optLong("at", 0L);
        JSONObject got = pxAt > m.at ? px.optJSONObject("p") : null;
        if (got != null) m.at = pxAt;
        for (JSONObject r : rows(o, "rows")) {
            Coin c = new Coin();
            c.from = r;
            c.sym = r.optString("s", "");
            c.name = r.optString("n", "");
            c.qty = num(r, "q");
            c.cost = num(r, "c");
            c.price = num(r, "p");
            c.value = num(r, "v");
            c.hasDay = r.has("ch");
            c.day = num(r, "ch");
            c.live = r.optInt("l", 0) == 1;
            m.was += c.value;
            JSONArray n = got != null && c.live ? got.optJSONArray(part + ":" + c.sym) : null;
            if (n != null && n.optDouble(0, 0) > 0 && rate > 0) {
                c.price = n.optDouble(0, 0);
                c.value = c.qty * c.price * rate;
                c.hasDay = n.length() > 1;
                if (c.hasDay) c.day = n.optDouble(1, 0);
            }
            m.value += c.value;
            m.cost += c.cost;
            m.rows.add(c);
        }
        // the smallest holdings are not listed one by one; the page sends their sum
        double mv = num(o, "mv");
        m.value += mv;
        m.was += mv;
        m.cost += num(o, "mc");
        m.n = Math.max(m.rows.size(), o.optInt("n", 0));
        Collections.sort(m.rows, (a, b) -> Double.compare(b.value, a.value));
        return m;
    }

    /** the newest prices the phone fetched by itself: {at, p: {"coin:BTC": [dollars, day change %]}} */
    JSONObject prices() {
        return kept("px");
    }

    /** something stored here by the phone itself, or an empty object */
    private JSONObject kept(String key) {
        try {
            return new JSONObject(p.getString(key, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static void savePrices(Context ctx, JSONObject px) {
        prefs(ctx).edit().putString("px", px.toString()).apply();
    }

    /** what the refresh button is doing: "" nothing, "busy" asking, "fail" could not get the prices */
    String fetching() {
        long busy = p.getLong("busy", 0L);
        if (busy > now) return "busy";
        return p.getBoolean("fail", false) ? "fail" : "";
    }

    static void setFetching(Context ctx, String state) {
        SharedPreferences.Editor e = prefs(ctx).edit();
        if ("busy".equals(state)) e.putLong("busy", System.currentTimeMillis() + 25000L);
        else e.remove("busy");
        if ("fail".equals(state)) e.putBoolean("fail", true);
        else e.remove("fail");
        e.apply();
    }

    // ---- targets, with the prices the watch on them saw while the app was closed ----

    /**
     * Keeps what the price watch (TkGoalReceiver) just saw, in dollars by alarm id, for the targets the page sent here
     * (while the figures are hidden there are none, so nothing is kept). True when a widget has something new to show.
     */
    static boolean saveGoals(Context ctx, Map<String, Double> saw) throws Exception {
        TkBoard b = new TkBoard(ctx);
        JSONObject was = b.kept("goals"), all = new JSONObject();
        boolean any = false;
        for (JSONObject r : rows(b.part("goal"), "rows")) {
            String id = r.optString("i", "");
            Double v = saw.get(id);
            JSONArray a = was.optJSONArray(id);
            if (v != null) {
                a = new JSONArray();
                a.put(v.doubleValue());
                a.put(b.now);
                any = true;
            }
            if (a != null) all.put(id, a);
        }
        if (any) b.p.edit().putString("goals", all.toString()).apply();
        return any;
    }

    /**
     * The targets and alarms as the page sent them, brought up to date with those prices (x: the goal in dollars, u: 1 when
     * it is reached from below; a price times k is said in f: a currency, or "%" for the profit). After the days that are
     * near, the one closest to its goal comes first; p 100 means it was reached, and the app will ring when it opens.
     */
    List<JSONObject> goals() {
        List<JSONObject> out = rows(part("goal"), "rows");
        JSONObject saw = kept("goals");
        boolean moved = false;
        for (JSONObject r : out) {
            JSONArray a = saw.optJSONArray(r.optString("i", ""));
            double price = a == null ? 0 : a.optDouble(0, 0), goal = num(r, "x"), is = price * num(r, "k");
            if (!(price > 0) || !(goal > 0) || a.optDouble(1, 0) <= num(r, "w")) continue;
            double part = r.optInt("u", 0) == 1 ? price / goal : goal / price;
            String cur = r.optString("f", "");
            try {
                r.put("p", part < 1 ? Math.min(99.9, part * 100) : 100.0);
                r.put("s", "এখন " + ("%".equals(cur) ? pct((is - 1) * 100, 1) : money(is, cur)));
                moved = true;
            } catch (JSONException ignored) {
                // the page's own figures stay
            }
        }
        if (!moved) return out;
        int days = 0;
        while (days < out.size() && !out.get(days).has("p")) days++;
        Collections.sort(out.subList(days, out.size()), (x, y) -> Double.compare(y.optDouble("p", -1), x.optDouble("p", -1)));
        return out;
    }

    // ---- numbers in Bangla ----

    static String bn(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('\u09E6' + (c - '0')) : c);
        }
        return b.toString();
    }

    static String bn(long n) {
        return bn(Long.toString(n));
    }

    /** currency: its sign, whether it is grouped in lakh, and how many decimals; the page's own table (CUR) */
    private static final String[][] CUR = {
        { "BDT", "৳", "L", "2" }, { "USDT", "₮", "", "2" }, { "USD", "$", "", "2" }, { "EUR", "€", "", "2" }, { "GBP", "£", "", "2" },
        { "SAR", "SR ", "", "2" }, { "AED", "AED ", "", "2" }, { "QAR", "QR ", "", "2" }, { "KWD", "KD ", "", "3" }, { "OMR", "OMR ", "", "3" },
        { "BHD", "BD ", "", "3" }, { "MYR", "RM ", "", "2" }, { "SGD", "S$", "", "2" }, { "INR", "₹", "L", "2" }, { "PKR", "Rs ", "L", "2" },
        { "CAD", "C$", "", "2" }, { "AUD", "A$", "", "2" }, { "JPY", "¥", "", "0" }, { "CNY", "CN¥", "", "2" }, { "CHF", "CHF ", "", "2" },
    };

    private static String[] cur(String code) {
        for (String[] c : CUR) if (c[0].equals(code)) return c;
        return CUR[0];
    }

    /** 1234567.5 with 2 decimals -> 12,34,567.50 (lakh) or 1,234,567.50 */
    private static String group(double a, int d, boolean lakh) {
        String s = new BigDecimal(Double.toString(a)).setScale(d, RoundingMode.HALF_UP).toPlainString();
        int dot = s.indexOf('.');
        String whole = dot < 0 ? s : s.substring(0, dot), rest = dot < 0 ? "" : s.substring(dot);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < whole.length(); i++) {
            int left = whole.length() - i;
            if (i > 0 && (lakh ? left == 3 || (left > 3 && (left - 3) % 2 == 0) : left % 3 == 0)) b.append(',');
            b.append(whole.charAt(i));
        }
        return b.append(rest).toString();
    }

    /** an amount as the page writes it (moneyCur): ৳১২,৩৪,৫৬৭, $১,২৩৪.৫০, small ones with as many decimals as they need */
    static String money(double v, String code) {
        String[] c = cur(code);
        boolean lakh = "L".equals(c[2]);
        int own = Integer.parseInt(c[3]);
        double a = Math.abs(v);
        int d;
        if (a == 0) d = lakh ? 0 : own;
        else if (a >= 1) d = lakh && a >= 100 ? 0 : own;
        else d = Math.min(12, (int) Math.ceil(-Math.log10(a)) + 3);
        return (v < 0 ? "-" : "") + c[1] + bn(group(a, d, lakh));
    }

    /** the same amount in shorter and shorter ways: whole, without decimals, then in লাখ or কোটি (মিলিয়ন, বিলিয়ন) */
    static List<String> forms(double v, String code) {
        List<String> out = new ArrayList<>();
        out.add(money(v, code));
        String[] c = cur(code);
        boolean lakh = "L".equals(c[2]);
        double a = Math.abs(v);
        String sign = (v < 0 ? "-" : "") + c[1];
        if (a >= 100 && !lakh) out.add(sign + bn(group(a, 0, false)));
        String[] word = lakh ? new String[] { "কোটি", "লাখ" } : new String[] { "ট্রিলিয়ন", "বিলিয়ন", "মিলিয়ন" };
        double[] unit = lakh ? new double[] { 1e7, 1e5 } : new double[] { 1e12, 1e9, 1e6 };
        for (int i = 0; i < unit.length; i++) {
            if (a < unit[i]) continue;
            // without a decimal only from ten on: 1.4 lakh is not "1 lakh"
            for (int d = 2; d >= (a / unit[i] >= 10 ? 0 : 1); d--) out.add(sign + bn(trim(a / unit[i], d)) + " " + word[i]);
            break;
        }
        return out;
    }

    /** up to d decimals, with no zeros at the end */
    static String trim(double a, int d) {
        BigDecimal x = new BigDecimal(Double.toString(a)).setScale(d, RoundingMode.HALF_UP);
        String s = x.signum() == 0 ? "0" : x.stripTrailingZeros().toPlainString();
        int dot = s.indexOf('.');
        String whole = dot < 0 ? s : s.substring(0, dot);
        return whole.length() > 3 ? group(Double.parseDouble(s), dot < 0 ? 0 : s.length() - dot - 1, false) : s;
    }

    /** a quantity, as the page writes it (qtyFmt) */
    static String qty(double q) {
        double a = Math.abs(q);
        return (q < 0 ? "-" : "") + bn(trim(a, a >= 1000 ? 2 : a >= 1 ? 4 : 8));
    }

    /** a dollar price: $৬৭,৫৪৩.২১, $০.০০০১২৩৪ */
    static String dollar(double v, boolean coin) {
        double a = Math.abs(v);
        int d = a >= 1 || a == 0 ? 2 : Math.min(10, (int) Math.ceil(-Math.log10(a)) + 3);
        return (coin ? "₮" : "$") + bn(group(a, d, false));
    }

    /** +৪.২৫%, -০.৩০% */
    static String pct(double x, int d) {
        String s = new BigDecimal(Double.toString(Math.abs(x))).setScale(d, RoundingMode.HALF_UP).toPlainString();
        boolean zero = s.matches("[0.]*");
        return (zero ? "" : x > 0 ? "+" : "-") + bn(s) + "%";
    }

    // ---- days ----

    static final String[] MONTHS = { "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর" };
    static final String[] MON = { "জানু", "ফেব", "মার্চ", "এপ্রি", "মে", "জুন", "জুলাই", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে" };
    /** one letter for each day, from Sunday */
    static final String[] DOW1 = { "র", "সো", "ম", "বু", "বৃ", "শু", "শ" };

    /** days since 1970 of a date (year, month 1-12, day), by the calendar alone */
    static int day(int y, int m, int d) {
        y -= m <= 2 ? 1 : 0;
        int era = Math.floorDiv(y, 400), yoe = y - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468;
    }

    /** the other way: {year, month 1-12, day} */
    static int[] date(int day) {
        int z = day + 719468, era = Math.floorDiv(z, 146097), doe = z - era * 146097;
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365, doy = doe - (365 * yoe + yoe / 4 - yoe / 100), mp = (5 * doy + 2) / 153;
        int m = mp + (mp < 10 ? 3 : -9);
        return new int[] { yoe + era * 400 + (m <= 2 ? 1 : 0), m, doy - (153 * mp + 2) / 5 + 1 };
    }

    /** "2026-12-22" -> its day number, or Integer.MIN_VALUE when it is no date */
    static int day(String ymd) {
        if (ymd == null || !ymd.matches("\\d{4}-\\d{2}-\\d{2}.*")) return Integer.MIN_VALUE;
        return day(Integer.parseInt(ymd.substring(0, 4)), Integer.parseInt(ymd.substring(5, 7)), Integer.parseInt(ymd.substring(8, 10)));
    }

    static String ymd(int day) {
        int[] d = date(day);
        return String.format(Locale.US, "%04d-%02d-%02d", d[0], d[1], d[2]);
    }

    static int dayOf(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return day(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** 0 Sunday .. 6 Saturday */
    static int dow(int day) {
        return Math.floorMod(day + 4, 7);
    }

    static int daysIn(int y, int m) {
        return (m == 12 ? day(y + 1, 1, 1) : day(y, m + 1, 1)) - day(y, m, 1);
    }

    /** "2026-12" of today */
    String month() {
        return ymd(today).substring(0, 7);
    }

    /** "2026-12" -> ডিসেম্বর */
    static String monthName(String ym) {
        try {
            return MONTHS[Integer.parseInt(ym.substring(5, 7)) - 1];
        } catch (RuntimeException e) {
            return "";
        }
    }

    static String monthShort(String ym) {
        try {
            return MON[Integer.parseInt(ym.substring(5, 7)) - 1];
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** আজ, গতকাল, or ২২ ডিসে (with the year when it is another one) */
    String dayName(int day) {
        if (day == today) return "আজ";
        if (day == today - 1) return "গতকাল";
        if (day == today + 1) return "আগামীকাল";
        return dayMonth(day);
    }

    String dayMonth(int day) {
        int[] d = date(day);
        return bn(d[2]) + " " + MON[d[1] - 1] + (d[0] == date(today)[0] ? "" : ", " + bn(d[0]));
    }

    /** when something is due: আজ, কাল, ৫ দিন বাকি, ৩ দিন পার */
    String dueIn(int day) {
        int n = day - today;
        return n < 0 ? bn(-n) + " দিন পার" : n == 0 ? "আজ" : n == 1 ? "আগামীকাল" : bn(n) + " দিন বাকি";
    }

    /** সকাল ৯:০৫, as the page writes a time */
    static String time(int h, int m) {
        String part = h < 4 ? "রাত" : h < 6 ? "ভোর" : h < 12 ? "সকাল" : h < 16 ? "দুপুর" : h < 18 ? "বিকাল" : h < 20 ? "সন্ধ্যা" : "রাত";
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return part + " " + bn(h12) + ":" + bn(String.format(Locale.US, "%02d", m));
    }

    /** the time of a moment, or its date when it was not today */
    String moment(long ms) {
        if (ms <= 0) return "";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        int d = dayOf(ms);
        return d == today ? time(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)) : dayMonth(d);
    }
}
