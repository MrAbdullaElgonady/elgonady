package com.elgonady.ayahwall;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class AyahWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Ayat.A a = Ayat.ofDay(c);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_ayah);
            v.setTextViewText(R.id.w_text, a.t);
            v.setTextViewText(R.id.w_ref, a.ref());
            Intent open = new Intent(c, MainActivity.class).putExtra("tab", 1);
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 6, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, v);
        }
    }
}
