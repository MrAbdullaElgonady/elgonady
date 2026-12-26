package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public class Prefs {
    public static final String[] TARGETS = {"الرئيسية", "القفل", "الاتنين"};
    public static final int[] MINUTES = {15, 60, 360, 1440};
    public static final String[] INTERVALS = {"١٥ دقيقة", "ساعة", "٦ ساعات", "يوم"};
    public static final String[] SOURCES = {"آيات", "مفضلتي", "نصي", "البسملة"};
    public static final String[] UNLOCK_EVENTS = {"عند القفل", "عند الفتح"};
    public static final int[] GAP_SECONDS = {10, 60, 300, 1800};
    public static final String[] GAPS = {"١٠ ثواني", "دقيقة", "٥ دقايق", "٣٠ دقيقة"};

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }

    /** -2 = by time of day, -1 = random, else index into Themes.ALL */
    public static int theme(Context c) { return sp(c).getInt("theme", Themes.ALL.length - 1); }
    public static void setTheme(Context c, int v) { sp(c).edit().putInt("theme", v).apply(); }

    /** مبدّل المظهر في الدراور: 0 حسب الجهاز، 1 فاتح، 2 غامق. */
    public static final int UI_AUTO = 0, UI_LIGHT = 1, UI_DARK = 2;
    public static int uiTheme(Context c) { return sp(c).getInt("uiTheme", UI_AUTO); }
    public static void setUiTheme(Context c, int v) { sp(c).edit().putInt("uiTheme", v).apply(); }
    public static boolean dark(Context c) {
        int t = uiTheme(c);
        if (t == UI_LIGHT) return false;
        if (t == UI_DARK) return true;
        return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    /** 0 home, 1 lock, 2 both */
    public static int target(Context c) { return sp(c).getInt("target", 1); }
    public static void setTarget(Context c, int v) { sp(c).edit().putInt("target", v).apply(); }
    public static int interval(Context c) { return sp(c).getInt("interval", 3); }
    public static void setInterval(Context c, int v) { sp(c).edit().putInt("interval", v).apply(); }
    public static boolean auto(Context c) { return sp(c).getBoolean("auto", false); }
    public static void setAuto(Context c, boolean v) { sp(c).edit().putBoolean("auto", v).apply(); }
    public static long last(Context c) { return sp(c).getLong("last", 0); }
    /** How many times the app was opened; used for the one-time support mention. */
    public static int opens(Context c) { return sp(c).getInt("opens", 0); }
    public static void bumpOpens(Context c) { sp(c).edit().putInt("opens", opens(c) + 1).apply(); }
    /** True once the support mention was shown and answered; it never comes back. */
    public static boolean supportSeen(Context c) { return sp(c).getBoolean("supportSeen", false); }
    public static String updateIgnored(Context c) { return sp(c).getString("updIgnored", ""); }
    public static void setUpdateIgnored(Context c, String v) { sp(c).edit().putString("updIgnored", v == null ? "" : v).apply(); }
    public static void setSupportSeen(Context c, boolean v) { sp(c).edit().putBoolean("supportSeen", v).apply(); }
    public static void setLast(Context c, long v) { sp(c).edit().putLong("last", v).apply(); }

    /** 0 ayat, 1 favorites, 2 custom text */
    public static int source(Context c) { return sp(c).getInt("source", 0); }
    public static void setSource(Context c, int v) { sp(c).edit().putInt("source", v).apply(); }
    public static String category(Context c) { return sp(c).getString("category", ""); }
    public static void setCategory(Context c, String v) { sp(c).edit().putString("category", v).apply(); }
    public static String customText(Context c) { return sp(c).getString("custom", ""); }
    public static void setCustomText(Context c, String v) { sp(c).edit().putString("custom", v).apply(); }
    /** 0 curated, 1 whole Quran, 2 one surah, 3 one juz */
    public static int poolMode(Context c) { return sp(c).getInt("poolMode", 0); }
    public static void setPoolMode(Context c, int v) { sp(c).edit().putInt("poolMode", v).apply(); }
    public static int poolValue(Context c) { return sp(c).getInt("poolValue", 1); }
    public static void setPoolValue(Context c, int v) { sp(c).edit().putInt("poolValue", v).apply(); }
    public static final String[] POOLS = {"آيات مختارة", "المصحف كله", "سورة", "جزء"};
    // remembrance on unlock (all opt-in)
    public static final int[] R_GAP_MIN = {0, 5, 15, 60};
    public static final String[] R_GAPS = {"كل مرة", "كل ٥ دقايق", "كل ١٥ دقيقة", "كل ساعة"};
    public static final int[] R_SECS = {4, 6, 10};
    public static final String[] R_SECS_L = {"٤ ثواني", "٦ ثواني", "١٠ ثواني"};
    public static boolean rOn(Context c) { return sp(c).getBoolean("rOn", false); }
    public static void setROn(Context c, boolean v) { sp(c).edit().putBoolean("rOn", v).apply(); }
    public static int rTypes(Context c) { return sp(c).getInt("rTypes", 31); }
    public static void setRTypes(Context c, int v) { sp(c).edit().putInt("rTypes", v).apply(); }
    public static int rGap(Context c) { return sp(c).getInt("rGap8", 0); }
    public static void setRGap(Context c, int v) { sp(c).edit().putInt("rGap8", v).apply(); }
    public static int rSecs(Context c) { return sp(c).getInt("rSecs", 1); }
    public static void setRSecs(Context c, int v) { sp(c).edit().putInt("rSecs", v).apply(); }
    public static long rLast(Context c) { return sp(c).getLong("rLast", 0); }
    public static void setRLast(Context c, long v) { sp(c).edit().putLong("rLast", v).apply(); }
    public static final int[] R_REP_MIN = {0, 10, 20, 30, 60};
    public static final String[] R_REPS = {"مرة واحدة بس", "كل ١٠ دقايق", "كل ٢٠ دقيقة", "كل ٣٠ دقيقة", "كل ساعة"};
    public static int rRepeat(Context c) { return sp(c).getInt("rRepeat", 0); }
    public static void setRRepeat(Context c, int v) { sp(c).edit().putInt("rRepeat", v).apply(); }
    public static final String[] R_VOICES = {"مقفول", "البسملة", "الصلاة على النبي ﷺ"};
    public static int rVoice(Context c) { return sp(c).getInt("rVoice8", 2); }
    public static void setRVoice(Context c, int v) { sp(c).edit().putInt("rVoice8", v).apply(); }
    /** Which clip of the chosen kind: -1 = a different one each time. */
    public static int rVar(Context c) { return sp(c).getInt("rVar", -1); }
    public static void setRVar(Context c, int v) { sp(c).edit().putInt("rVar", v).apply(); }
    public static boolean rLoud(Context c) { return sp(c).getBoolean("rLoud", false); }
    public static void setRLoud(Context c, boolean v) { sp(c).edit().putBoolean("rLoud", v).apply(); }
    public static boolean rSpeak(Context c) { return sp(c).getBoolean("rSpeak", true); }
    public static void setRSpeak(Context c, boolean v) { sp(c).edit().putBoolean("rSpeak", v).apply(); }
    public static boolean needService(Context c) { return unlockOn(c) || rOn(c) || shadeOn(c); }
    /** Opt-in: one calm ongoing notification in the shade with the next prayer and quick buttons. */
    public static boolean shadeOn(Context c) { return sp(c).getBoolean("shadeOn", false); }
    public static void setShadeOn(Context c, boolean v) { sp(c).edit().putBoolean("shadeOn", v).apply(); }
    public static int font(Context c) { return sp(c).getInt("font", 0); }
    public static void setFont(Context c, int v) { sp(c).edit().putInt("font", v).apply(); }
    public static boolean photoOn(Context c) { return sp(c).getBoolean("photoOn", false); }
    public static void setPhotoOn(Context c, boolean v) { sp(c).edit().putBoolean("photoOn", v).apply(); }

    public static Set<String> favorites(Context c) { return new HashSet<>(sp(c).getStringSet("favs", new HashSet<String>())); }
    public static boolean isFav(Context c, String k) { return favorites(c).contains(k); }
    public static void setFav(Context c, String k, boolean on) {
        Set<String> s = favorites(c);
        if (on) s.add(k); else s.remove(k);
        sp(c).edit().putStringSet("favs", s).apply();
    }
    public static void toggleFav(Context c, String k) {
        Set<String> s = favorites(c);
        if (!s.remove(k)) s.add(k);
        sp(c).edit().putStringSet("favs", s).apply();
    }

    public static boolean morningOn(Context c) { return sp(c).getBoolean("mOn", false); }
    public static void setMorningOn(Context c, boolean v) { sp(c).edit().putBoolean("mOn", v).apply(); }
    public static int morningTime(Context c) { return sp(c).getInt("mTime", 6 * 60 + 30); }
    public static void setMorningTime(Context c, int v) { sp(c).edit().putInt("mTime", v).apply(); }
    public static boolean eveningOn(Context c) { return sp(c).getBoolean("eOn", false); }
    public static void setEveningOn(Context c, boolean v) { sp(c).edit().putBoolean("eOn", v).apply(); }
    public static int eveningTime(Context c) { return sp(c).getInt("eTime", 17 * 60 + 30); }
    public static void setEveningTime(Context c, int v) { sp(c).edit().putInt("eTime", v).apply(); }

    // ---- الاستماع للقرآن
    public static String qReciter(Context c) { return sp(c).getString("qRec", "ar.alafasy"); }
    public static void setQReciter(Context c, String v) { sp(c).edit().putString("qRec", v).apply(); }
    public static int qQuality(Context c) { return sp(c).getInt("qQ", 128); }
    public static void setQQuality(Context c, int v) { sp(c).edit().putInt("qQ", v).apply(); }
    public static boolean qSingle(Context c) { return sp(c).getBoolean("qSingle", false); }
    /** التكرار: ٠ مقفول، ١ الآية، ٢ السورة. */
    public static int qRepeatMode(Context c) { return sp(c).getInt("qRepMode", 0); }
    public static void setQRepeatMode(Context c, int v) { sp(c).edit().putInt("qRepMode", v).apply(); }
    /** عدد المرات: ١/٣/٥، و٠ = مستمر. */
    public static int qRepeatCount(Context c) { return sp(c).getInt("qRepCount", 1); }
    public static void setQRepeatCount(Context c, int v) { sp(c).edit().putInt("qRepCount", v).apply(); }

    /** مؤقت النوم: ٠ = مقفول، أو ١٥/٣٠/٦٠ دقيقة. */
    public static int qSleep(Context c) { return sp(c).getInt("qSleep", 0); }
    public static void setQSleep(Context c, int v) { sp(c).edit().putInt("qSleep", v).apply(); }
    /** يوقف في آخر السورة الحالية (مرة واحدة). */
    public static boolean qStopSurah(Context c) { return sp(c).getBoolean("qStopSurah", false); }
    public static void setQStopSurah(Context c, boolean v) { sp(c).edit().putBoolean("qStopSurah", v).apply(); }

    /** آخر آية سمعها المستخدم — «كمّل من حيث وقفت». */
    public static int qLast(Context c) { return sp(c).getInt("qLast", -1); }
    public static void setQLast(Context c, int v) { sp(c).edit().putInt("qLast", v).apply(); }
    public static long qLastAt(Context c) { return sp(c).getLong("qLastAt", 0); }
    public static void setQLastAt(Context c, long v) { sp(c).edit().putLong("qLastAt", v).apply(); }

    public static void setQSingle(Context c, boolean v) { sp(c).edit().putBoolean("qSingle", v).apply(); }

    public static boolean unlockOn(Context c) { return sp(c).getBoolean("uOn", false); }
    public static void setUnlockOn(Context c, boolean v) { sp(c).edit().putBoolean("uOn", v).apply(); }
    public static int unlockEvent(Context c) { return sp(c).getInt("uEvent", 0); }
    public static void setUnlockEvent(Context c, int v) { sp(c).edit().putInt("uEvent", v).apply(); }
    public static int unlockGap(Context c) { return sp(c).getInt("uGap", 1); }
    public static void setUnlockGap(Context c, int v) { sp(c).edit().putInt("uGap", v).apply(); }
}
