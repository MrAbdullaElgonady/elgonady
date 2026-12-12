package com.elgonady.ayahwall;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Streak, qada and statistics over the prayer log. Plain Java (no Android types) so the rules can
 * be tested off the phone: SalahLog stores five digits per day, everything that reads them is here.
 *
 * The five states, per prayer per day:
 *   NONE   not logged yet
 *   ONTIME prayed inside its time
 *   LATE   prayed after its time, still on its own day
 *   MISSED the day ended without it: it becomes a debt in the qada list
 *   QADA   a debt the user cleared later
 */
public class SalahStats {
    public static final int NONE = 0, ONTIME = 1, LATE = 2, MISSED = 3, QADA = 4;
    /** The three states the user picks from on the day itself, in log order. */
    public static final String[] LABELS = {"في وقتها", "متأخرة", "فاتت"};
    public static final String[] PRAYERS = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};

    static int at(int[] day, int i) {
        if (day == null || i < 0 || i >= day.length) return NONE;
        int v = day[i];
        return v < NONE || v > QADA ? NONE : v;
    }

    /** Prayed on its own day: on time or late. This is what today's progress counts. */
    public static int prayed(int[] day) {
        int n = 0;
        for (int i = 0; i < 5; i++) if (at(day, i) == ONTIME || at(day, i) == LATE) n++;
        return n;
    }

    /** Kept for the older callers: how many of the five were prayed on their own day. */
    public static int done(int[] day) { return prayed(day); }

    public static int onTime(int[] day) {
        int n = 0;
        for (int i = 0; i < 5; i++) if (at(day, i) == ONTIME) n++;
        return n;
    }

    /** Prayers whose day ended without them: still owed in the qada list. */
    public static int owed(int[] day) {
        int n = 0;
        for (int i = 0; i < 5; i++) if (at(day, i) == MISSED) n++;
        return n;
    }

    /** Debts cleared later. */
    public static int settled(int[] day) {
        int n = 0;
        for (int i = 0; i < 5; i++) if (at(day, i) == QADA) n++;
        return n;
    }

    /**
     * THE STREAK RULE - the one place it lives, so it can be changed in a single edit.
     * A day counts once all five were prayed on their own day (on time or late). A prayer made up
     * later never restores the streak: the streak stays honest. To also accept late-only days,
     * change the body; to require every prayer on time, count ONTIME instead.
     */
    public static boolean countsForStreak(int[] day) { return prayed(day) == 5; }

    /** A day that counts for the streak. */
    public static boolean complete(int[] day) { return countsForStreak(day); }

    /** Nothing left owed on this day: every prayer is on time, late, or made up later. */
    public static boolean recorded(int[] day) {
        for (int i = 0; i < 5; i++) {
            int s = at(day, i);
            if (s == NONE || s == MISSED) return false;
        }
        return true;
    }

    public static int ymd(Calendar c) {
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }

    public static int today() { return ymd(Calendar.getInstance()); }

    public static int year(int ymd) { return ymd / 10000; }
    public static int month(int ymd) { return (ymd / 100) % 100; }
    public static int dayOfMonth(int ymd) { return ymd % 100; }

    /** The date a number of days away, as yyyymmdd; noon keeps it clear of daylight-saving edges. */
    public static int shift(int ymd, int days) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year(ymd), month(ymd) - 1, dayOfMonth(ymd), 12, 0, 0);
        c.add(Calendar.DAY_OF_MONTH, days);
        return ymd(c);
    }

    /**
     * Consecutive complete days ending today. A day still in progress does not break the run: until
     * today is complete the count starts at yesterday, so the number never drops during the day.
     */
    public static int streak(Map<Integer, int[]> log, int today) {
        if (log == null) return 0;
        int d = complete(log.get(today)) ? today : shift(today, -1);
        int n = 0;
        while (n < 3650 && complete(log.get(d))) { n++; d = shift(d, -1); }
        return n;
    }

    /** The longest run the log holds. */
    public static int best(Map<Integer, int[]> log, int today) {
        if (log == null || log.isEmpty()) return 0;
        int oldest = today;
        for (Integer k : log.keySet()) if (k != null && k < oldest) oldest = k;
        int run = 0, best = 0, guard = 0;
        for (int d = oldest; d <= today && guard < 4000; d = shift(d, 1), guard++) {
            if (complete(log.get(d))) { run++; if (run > best) best = run; } else run = 0;
        }
        return best;
    }

    /** Counts per prayer for one month: [0] on time, [1] late, [2] still owed, [3] made up later. */
    public static int[][] monthCounts(Map<Integer, int[]> log, int y, int m) {
        int[][] r = new int[4][5];
        for (int d = 1; d <= 31; d++) {
            int key = y * 10000 + m * 100 + d;
            if (dayOfMonth(shift(key, 0)) != d) continue; // past the end of a short month
            int[] day = log.get(key);
            for (int i = 0; i < 5; i++) {
                int s = at(day, i);
                if (s == ONTIME) r[0][i]++;
                else if (s == LATE) r[1][i]++;
                else if (s == MISSED) r[2][i]++;
                else if (s == QADA) r[3][i]++;
            }
        }
        return r;
    }

    /** Complete days (streak days) in one month. */
    public static int monthComplete(Map<Integer, int[]> log, int y, int m) {
        int n = 0;
        for (int d = 1; d <= 31; d++) {
            int key = y * 10000 + m * 100 + d;
            if (dayOfMonth(shift(key, 0)) != d) continue;
            if (complete(log.get(key))) n++;
        }
        return n;
    }

    /**
     * The qada list: every prayer still owed, oldest first, as {yyyymmdd, prayerIndex}.
     * Nothing here blames anyone; it is a list to work through whenever the user wants.
     */
    public static List<int[]> qada(Map<Integer, int[]> log) {
        List<int[]> out = new ArrayList<>();
        if (log == null) return out;
        for (Map.Entry<Integer, int[]> e : log.entrySet()) {
            int d = e.getKey() == null ? 0 : e.getKey();
            for (int i = 0; i < 5; i++) if (at(e.getValue(), i) == MISSED) out.add(new int[]{d, i});
        }
        Collections.sort(out, new Comparator<int[]>() {
            @Override public int compare(int[] a, int[] b) {
                if (a[0] != b[0]) return a[0] < b[0] ? -1 : 1;
                return a[1] - b[1];
            }
        });
        return out;
    }

    /** How many prayers are owed in total. */
    public static int qadaCount(Map<Integer, int[]> log) { return qada(log).size(); }
}
