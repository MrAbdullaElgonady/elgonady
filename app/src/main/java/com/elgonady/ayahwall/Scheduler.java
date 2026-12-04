package com.elgonady.ayahwall;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

/** Two independent triggers (WorkManager + inexact repeating alarm). Applier.applyIfDue() prevents double changes. */
public class Scheduler {
    static final String WORK = "ayah_wall";

    static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction("com.elgonady.ayahwall.TICK");
        return PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void schedule(Context c) {
        Context app = c.getApplicationContext();
        long min = Prefs.MINUTES[Prefs.interval(app)];
        PeriodicWorkRequest r = new PeriodicWorkRequest.Builder(WallWorker.class, min, TimeUnit.MINUTES).build();
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, r);
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        long ms = min * 60_000L;
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, ms, alarmIntent(app));
    }

    public static void cancel(Context c) {
        Context app = c.getApplicationContext();
        WorkManager.getInstance(app).cancelUniqueWork(WORK);
        ((AlarmManager) app.getSystemService(Context.ALARM_SERVICE)).cancel(alarmIntent(app));
    }
}
