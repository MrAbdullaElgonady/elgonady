package com.elgonady.ayahwall;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class PrayerWidget extends AppWidgetProvider {
    static final int[] IDS = {R.id.p0, R.id.p1, R.id.p2, R.id.p3, R.id.p4};
    static final int[] TIMES = {R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4};

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c, m, ids); }

    public static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PrayerWidget.class));
        if (ids != null && ids.length > 0) update(c, m, ids);
    }

    static void update(Context c, AppWidgetManager m, int[] ids) {
        long[] t = PrayerManager.dayMillis(c, 0);
        PrayerManager.Next n = PrayerManager.next(c, false);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_prayer);
            for (int k = 0; k < 5; k++) {
                v.setTextViewText(IDS[k], PPrefs.PRAYERS[k]);
                long at = t[PPrefs.PRAYER_IDX[k]];
                v.setTextViewText(TIMES[k], at > 0 ? PrayerManager.fmt(at) : "-");
                v.setTextColor(IDS[k], n != null && n.prayer == k ? 0xFFE8D9A8 : 0xFFFFFFFF);
            }
            v.setTextViewText(R.id.p_head, n != null ? "الصلاة الجاية: " + PPrefs.PRAYERS[n.prayer] + " " + PrayerManager.fmt(n.at) : "مواقيت الصلاة");
            v.setTextViewText(R.id.p_loc, PPrefs.locationName(c));
            Intent open = new Intent(c, MainActivity.class).putExtra("tab", 3);
            v.setOnClickPendingIntent(R.id.p_root, PendingIntent.getActivity(c, 33, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, v);
        }
    }
}
