package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    public static final String[] TARGETS = {"الرئيسية", "القفل", "الاتنين"};
    public static final int[] MINUTES = {15, 60, 360, 1440};
    public static final String[] INTERVALS = {"15 دقيقة", "ساعة", "6 ساعات", "يوم"};

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }
    /** -1 = random theme each time */
    public static int theme(Context c) { return sp(c).getInt("theme", 0); }
    public static void setTheme(Context c, int v) { sp(c).edit().putInt("theme", v).apply(); }
    /** 0 home, 1 lock, 2 both */
    public static int target(Context c) { return sp(c).getInt("target", 1); }
    public static void setTarget(Context c, int v) { sp(c).edit().putInt("target", v).apply(); }
    public static int interval(Context c) { return sp(c).getInt("interval", 3); }
    public static void setInterval(Context c, int v) { sp(c).edit().putInt("interval", v).apply(); }
    public static boolean auto(Context c) { return sp(c).getBoolean("auto", false); }
    public static void setAuto(Context c, boolean v) { sp(c).edit().putBoolean("auto", v).apply(); }
    public static long last(Context c) { return sp(c).getLong("last", 0); }
    public static void setLast(Context c, long v) { sp(c).edit().putLong("last", v).apply(); }
}
