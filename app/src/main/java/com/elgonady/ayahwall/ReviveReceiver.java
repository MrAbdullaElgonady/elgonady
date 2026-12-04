package com.elgonady.ayahwall;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Brings the quiet background service back after the app is swiped away from the recent apps list,
 * and re-arms everything else while it is at it. An alarm is used because Android 12+ does not let a
 * dying app start a foreground service from the background on its own.
 */
public class ReviveReceiver extends BroadcastReceiver {
    static final String ACTION = "com.elgonady.ayahwall.REVIVE";

    /** Asks the system to wake us up in a moment and restart the service. */
    public static void rearm(Context c, long delayMs) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(c, ReviveReceiver.class).setAction(ACTION);
            PendingIntent p = PendingIntent.getBroadcast(c, 36, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.cancel(p);
            long at = System.currentTimeMillis() + delayMs;
            // Exact on purpose: a broadcast from an exact alarm is one of the few cases where Android 12+
            // lets an app start a foreground service from the background again.
            if (PrayerManager.canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            else am.set(AlarmManager.RTC_WAKEUP, at, p);
        } catch (Throwable ignored) { }
    }

    @Override public void onReceive(Context c, Intent i) {
        try {
            if (!Prefs.needService(c)) return;
            UnlockService.start(c);
            PrayerManager.schedule(c);
            Notifier.schedule(c);
            NurWidget.schedule(c);
        } catch (Throwable ignored) { }
    }
}
