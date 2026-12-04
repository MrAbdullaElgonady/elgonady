package com.elgonady.ayahwall;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.util.Random;

/** Calm home-screen widgets (small / medium / large). Tap the card for the next text, tap the title to open the app. */
public class NurWidget extends AppWidgetProvider {
    public static final String[] THEMES = {"زيتوني", "فاتح", "رمل", "ليلي"};
    static final int[] BG = {R.drawable.wbg_olive, R.drawable.wbg_light, R.drawable.wbg_sand, R.drawable.wbg_night};
    static final int[] TXT = {0xFFFFFFFF, 0xFF1F2B1B, 0xFF3A2A14, 0xFFE9EFE4};
    static final int[] REF = {0xFFE8D9A8, 0xFF4F6F3A, 0xFF7A5324, 0xFFC9B27A};
    public static final String[] TYPES = {"متنوّع", "آيات", "أذكار", "البسملة", "الصلاة على النبي", "أحاديث"};
    public static final int[] INTERVAL_MIN = {30, 60, 180, 720};
    public static final String[] INTERVALS = {"كل نص ساعة", "كل ساعة", "كل ٣ ساعات", "مرتين في اليوم"};
    static final String ACT_NEXT = "com.elgonady.ayahwall.WIDGET_NEXT", ACT_TICK = "com.elgonady.ayahwall.WIDGET_TICK";
    static final Random RND = new Random();

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }
    public static int theme(Context c, int id) { return sp(c).getInt("w" + id + "t", 0); }
    public static int type(Context c, int id) { return sp(c).getInt("w" + id + "c", 0); }
    public static void save(Context c, int id, int theme, int type) { sp(c).edit().putInt("w" + id + "t", theme).putInt("w" + id + "c", type).remove("w" + id + "x").apply(); }
    public static int interval(Context c) { return sp(c).getInt("wInt", 1); }
    public static void setInterval(Context c, int v) { sp(c).edit().putInt("wInt", v).apply(); }

    int layout() { return R.layout.widget_small; }
    int size() { return 0; } // 0 small, 1 medium, 2 large

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) update(c, m, id, false); schedule(c); }

    @Override public void onEnabled(Context c) { schedule(c); }

    @Override public void onDeleted(Context c, int[] ids) {
        SharedPreferences.Editor e = sp(c).edit();
        for (int id : ids) e.remove("w" + id + "t").remove("w" + id + "c").remove("w" + id + "x").remove("w" + id + "s").remove("w" + id + "r").remove("w" + id + "h");
        e.apply();
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) { update(c, m, id, false); }

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (ACT_NEXT.equals(a)) {
            int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
            if (id != 0) update(c, AppWidgetManager.getInstance(c), id, true);
        } else if (ACT_TICK.equals(a)) { refreshAll(c, true); schedule(c); }
        else super.onReceive(c, i);
    }

    public static void refreshAll(Context c, boolean fresh) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (Class<?> k : new Class<?>[]{NurSmall.class, NurMedium.class, NurLarge.class}) {
            for (int id : m.getAppWidgetIds(new ComponentName(c, k))) update(c, m, id, fresh);
        }
    }

    public static void schedule(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(app, 80, new Intent(app, NurSmall.class).setAction(ACT_TICK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        AppWidgetManager m = AppWidgetManager.getInstance(app);
        int n = 0;
        for (Class<?> k : new Class<?>[]{NurSmall.class, NurMedium.class, NurLarge.class}) n += m.getAppWidgetIds(new ComponentName(app, k)).length;
        if (n == 0) return;
        long gap = INTERVAL_MIN[interval(app)] * 60_000L;
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + gap, gap, pi); // does not wake the phone: quiet
    }

    static void update(Context c, AppWidgetManager m, int id, boolean fresh) {
        int lay = R.layout.widget_small, size = 0;
        android.appwidget.AppWidgetProviderInfo pi = m.getAppWidgetInfo(id);
        if (pi != null) {
            String cn = pi.provider.getClassName();
            if (cn.endsWith("NurMedium")) { lay = R.layout.widget_medium; size = 1; }
            else if (cn.endsWith("NurLarge")) { lay = R.layout.widget_large; size = 2; }
        }
        int th = theme(c, id), ty = type(c, id);
        SharedPreferences p = sp(c);
        String t = p.getString("w" + id + "x", null), s = p.getString("w" + id + "s", ""), r = p.getString("w" + id + "r", ""), h = p.getString("w" + id + "h", "");
        if (fresh || t == null) {
            int kind;
            // widget types: 1 ayat, 2 adhkar, 3 basmala, 4 salawat, 5 hadith -> Remembrance types 1,3,4,0,2
            if (ty == 1) kind = 1; else if (ty == 2) kind = 3; else if (ty == 3) kind = 4; else if (ty == 4) kind = 0; else if (ty == 5) kind = 2;
            else kind = new int[]{1, 3, 0, 4, 2}[RND.nextInt(5)];
            Remembrance.Item it = Remembrance.pickType(c, kind);
            if (it == null) it = Remembrance.pickType(c, 4);
            t = it.text; s = it.src; h = it.title;
            p.edit().putString("w" + id + "x", t).putString("w" + id + "s", s).putString("w" + id + "h", h).apply();
        }
        RemoteViews v = new RemoteViews(c.getPackageName(), lay);
        v.setInt(R.id.w_root, "setBackgroundResource", BG[th]);
        v.setTextViewText(R.id.w_title, "نور الجنيدي  •  " + h); v.setTextColor(R.id.w_title, REF[th]);
        v.setTextViewText(R.id.w_text, t); v.setTextColor(R.id.w_text, TXT[th]);
        float base = size == 2 ? 20 : size == 1 ? 16 : 15;
        float sz = t.length() > 220 ? base - 5 : t.length() > 120 ? base - 3 : t.length() > 60 ? base - 1 : base + 1;
        v.setTextViewTextSize(R.id.w_text, TypedValue.COMPLEX_UNIT_SP, Math.max(11, sz));
        v.setTextViewText(R.id.w_ref, s); v.setTextColor(R.id.w_ref, REF[th]);
        if (size >= 1) {
            PrayerManager.Next n = PrayerManager.next(c, false);
            if (n != null) {
                long mins = Math.max(0, (n.at - System.currentTimeMillis()) / 60000);
                v.setTextViewText(R.id.n_name, "الصلاة الجاية: " + PPrefs.PRAYERS[n.prayer]); v.setTextColor(R.id.n_name, TXT[th]);
                v.setTextViewText(R.id.n_time, PrayerManager.fmt(n.at) + "  (باقي " + (mins / 60) + " س " + (mins % 60) + " د)"); v.setTextColor(R.id.n_time, REF[th]);
            }
        }
        if (size == 2) {
            long[] day = PrayerManager.dayMillis(c, 0);
            PrayerManager.Next n = PrayerManager.next(c, false);
            for (int k = 0; k < 5; k++) {
                v.setTextViewText(PrayerWidget.IDS[k], PPrefs.PRAYERS[k]); v.setTextColor(PrayerWidget.IDS[k], n != null && n.prayer == k ? REF[th] : TXT[th]);
                long at = day[PPrefs.PRAYER_IDX[k]];
                v.setTextViewText(PrayerWidget.TIMES[k], at > 0 ? PrayerManager.fmt(at) : "-"); v.setTextColor(PrayerWidget.TIMES[k], n != null && n.prayer == k ? REF[th] : TXT[th]);
            }
        }
        Class<?> cls = size == 2 ? NurLarge.class : size == 1 ? NurMedium.class : NurSmall.class;
        Intent next = new Intent(c, cls).setAction(ACT_NEXT).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        v.setOnClickPendingIntent(R.id.w_text, PendingIntent.getBroadcast(c, id, next, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.w_ref, PendingIntent.getBroadcast(c, id, next, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", size == 0 ? 1 : 3);
        v.setOnClickPendingIntent(R.id.w_title, PendingIntent.getActivity(c, 1000 + id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }

    public static void updateOne(Context c, AppWidgetManager m, int id) { update(c, m, id, true); }
}
