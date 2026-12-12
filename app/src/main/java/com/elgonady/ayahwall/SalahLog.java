package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;

/**
 * The prayer log itself: one five-digit string per day ("0" not logged, "1" on time, "2" late,
 * "3" missed and still owed, "4" made up later). It only stores; every rule about the numbers
 * lives in SalahStats.
 */
public class SalahLog {
    static final String PREFIX = "sl";

    /**
     * The log lives in its own prefs file ("salah_log") so the backup rules can exclude it by name:
     * prayer history never leaves the phone through the cloud backup.
     */
    static final String FILE = "salah_log";

    static SharedPreferences sp(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    /**
     * One-time move from the old shared prefs file ("ayahwall") to the log's own file, then the old
     * keys are removed. Anyone who used an earlier build keeps their history.
     */
    static void migrate(Context c) {
        SharedPreferences p = sp(c);
        if (p.getBoolean("slMigrated", false)) return;
        SharedPreferences old = c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE);
        SharedPreferences.Editor pe = p.edit(), oe = old.edit();
        for (java.util.Map.Entry<String, ?> e : old.getAll().entrySet()) {
            String k = e.getKey();
            if (k == null) continue;
            boolean day = k.startsWith(PREFIX) && k.length() == PREFIX.length() + 8;
            if (!day && !k.equals("slPruned") && !k.equals("salahOn")) continue;
            Object v = e.getValue();
            if (v instanceof String) pe.putString(k, (String) v);
            else if (v instanceof Boolean) pe.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) pe.putInt(k, (Integer) v);
            oe.remove(k);
        }
        pe.putBoolean("slMigrated", true);
        pe.apply();
        oe.apply();
    }
    static String key(int ymd) { return PREFIX + ymd; }

    /** Every public reader and writer goes through here, so the old file is drained exactly once. */
    static SharedPreferences p(Context c) { migrate(c); return sp(c); }

    /** The feature is opt-in: nothing is logged, scheduled or asked for until the user turns it on. */
    public static boolean on(Context c) { return p(c).getBoolean("salahOn", false); }
    public static void setOn(Context c, boolean v) { p(c).edit().putBoolean("salahOn", v).apply(); }

    public static int[] day(Context c, int ymd) { return parse(p(c).getString(key(ymd), "")); }

    static int[] parse(String s) {
        int[] r = new int[5];
        if (s == null) return r;
        for (int i = 0; i < 5 && i < s.length(); i++) {
            char ch = s.charAt(i);
            r[i] = ch >= '0' && ch <= '4' ? ch - '0' : 0;
        }
        return r;
    }

    /** Logs one prayer; tapping the state it already has clears it, so a wrong tap is one tap to undo. */
    public static void set(Context c, int ymd, int prayer, int status) {
        if (prayer < 0 || prayer > 4) return;
        migrate(c);
        int[] d = day(c, ymd);
        d[prayer] = d[prayer] == status ? SalahStats.NONE : status;
        save(c, ymd, d);
    }

    static void save(Context c, int ymd, int[] d) {
        StringBuilder b = new StringBuilder(5);
        for (int i = 0; i < 5; i++) b.append((char) ('0' + Math.max(0, Math.min(4, d[i]))));
        sp(c).edit().putString(key(ymd), b.toString()).apply();
    }

    /** Every day the log holds, keyed yyyymmdd. */
    public static Map<Integer, int[]> all(Context c) {
        migrate(c);
        Map<Integer, int[]> m = new HashMap<>();
        for (Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
            String k = e.getKey();
            if (k == null || !k.startsWith(PREFIX) || k.length() != PREFIX.length() + 8) continue;
            try { m.put(Integer.parseInt(k.substring(PREFIX.length())), parse((String) e.getValue())); }
            catch (Exception ignored) { }
        }
        return m;
    }

    /** Wipes the whole log (every day, every prayer) but leaves the feature switched on. */
    public static void clear(Context c) {
        migrate(c);
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k != null && k.startsWith(PREFIX)) e.remove(k);
        e.remove("slPruned").apply();
    }

    /** Drops days older than 400, once a day: the streak only ever needs the recent past. */
    public static void prune(Context c, int today) {
        migrate(c);
        SharedPreferences p = sp(c);
        if (p.getInt("slPruned", 0) == today) return;
        int cut = SalahStats.shift(today, -400);
        SharedPreferences.Editor e = p.edit();
        for (String k : p.getAll().keySet()) {
            if (k == null || !k.startsWith(PREFIX) || k.length() != PREFIX.length() + 8) continue;
            try { if (Integer.parseInt(k.substring(PREFIX.length())) < cut) e.remove(k); } catch (Exception ignored) { }
        }
        e.putInt("slPruned", today).apply();
    }
}
