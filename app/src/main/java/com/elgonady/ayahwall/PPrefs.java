package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;

public class PPrefs {
    public static final String[] SOUNDS = {"أذان ١ (قصير)", "أذان ٢", "تنبيه هادئ قصير", "صوت الإشعار الافتراضي", "أذان ٣ (عاصم جاويد)", "أذان ٤ (عاصم جاويد، الثاني)", "أذان ٥ (محمد بابر)", "أذان ٦ (مسجد KLCC)", "أذان ٧ (مسجد النبي، ejaz215)", "ملف صوت من عندي"};
    public static final String[] SOUND_KEYS = {"adhan1", "adhan2", "soft_alert", "", "adhan3", "adhan4", "adhan5", "adhan6", "adhan7", "custom"};
    public static final int CUSTOM = 9;
    public static final String[] ASR = {"الجمهور (ظل مثل الشيء)", "الحنفي (ظل مثلين)"};
    public static final String[] PRAYERS = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    static final int[] PRAYER_IDX = {0, 2, 3, 4, 5}; // index into PrayerCalc arrays

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }

    public static boolean on(Context c) { return sp(c).getBoolean("pOn", false); }
    public static void setOn(Context c, boolean v) { sp(c).edit().putBoolean("pOn", v).apply(); }
    public static int method(Context c) { return sp(c).getInt("pMethod", 0); }
    public static void setMethod(Context c, int v) { sp(c).edit().putInt("pMethod", v).apply(); }
    public static int asr(Context c) { return sp(c).getInt("pAsr", 0); }
    public static void setAsr(Context c, int v) { sp(c).edit().putInt("pAsr", v).apply(); }
    public static boolean prayerOn(Context c, int i) { return sp(c).getBoolean("pp" + i, true); }
    public static void setPrayerOn(Context c, int i, boolean v) { sp(c).edit().putBoolean("pp" + i, v).apply(); }
    /** adjustment in minutes for PrayerCalc index (0..5) */
    public static int adj(Context c, int idx) { return sp(c).getInt("adj" + idx, 0); }
    public static void setAdj(Context c, int idx, int v) { sp(c).edit().putInt("adj" + idx, v).apply(); }
    public static int fajrSound(Context c) { return sp(c).getInt("sFajr", 1); }
    public static void setFajrSound(Context c, int v) { sp(c).edit().putInt("sFajr", v).apply(); }
    public static int otherSound(Context c) { return sp(c).getInt("sOther", 0); }
    public static void setOtherSound(Context c, int v) { sp(c).edit().putInt("sOther", v).apply(); }

    public static String customName(Context c) { return sp(c).getString("customName", ""); }
    public static void setCustomName(Context c, String v) { sp(c).edit().putString("customName", v).apply(); }
    public static java.io.File customFile(Context c) { return new java.io.File(c.getFilesDir(), "custom_adhan.bin"); }
    public static boolean onboarded(Context c) { return sp(c).getBoolean("onboarded", false); }
    public static void setOnboarded(Context c, boolean v) { sp(c).edit().putBoolean("onboarded", v).apply(); }

    /** -1 = GPS (last known), else index in Cities */
    public static int city(Context c) { return sp(c).getInt("pCity", 0); }
    public static void setCity(Context c, int v) { sp(c).edit().putInt("pCity", v).apply(); }
    public static double lat(Context c) { return Double.longBitsToDouble(sp(c).getLong("gLat", Double.doubleToLongBits(30.0444))); }
    public static double lng(Context c) { return Double.longBitsToDouble(sp(c).getLong("gLng", Double.doubleToLongBits(31.2357))); }
    public static long gpsTime(Context c) { return sp(c).getLong("gTime", 0); }
    public static void setGps(Context c, double lat, double lng) {
        sp(c).edit().putLong("gLat", Double.doubleToLongBits(lat)).putLong("gLng", Double.doubleToLongBits(lng)).putLong("gTime", System.currentTimeMillis()).apply();
    }
    public static boolean hasGps(Context c) { return sp(c).getLong("gTime", 0) > 0; }

    /** Active location {lat,lng}. */
    public static double[] location(Context c) {
        int city = city(c);
        if (city < 0 && hasGps(c)) return new double[]{lat(c), lng(c)};
        if (city < 0) city = 0;
        return Cities.LL[city];
    }
    public static String locationName(Context c) {
        int city = city(c);
        if (city < 0 && hasGps(c)) return "موقعي (GPS)";
        return Cities.NAMES[city < 0 ? 0 : city];
    }
}
