package com.elgonady.ayahwall;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import java.util.Calendar;

public class Notifier {
    public static final String CH_ADHKAR = "adhkar", CH_SERVICE = "service";

    public static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CH_ADHKAR, "الأذكار", NotificationManager.IMPORTANCE_DEFAULT));
        NotificationChannel s = new NotificationChannel(CH_SERVICE, "تغيير الخلفية مع القفل", NotificationManager.IMPORTANCE_MIN);
        s.setShowBadge(false);
        nm.createNotificationChannel(s);
    }

    static PendingIntent pi(Context c, boolean morning) {
        Intent i = new Intent(c, NotifReceiver.class).setAction("com.elgonady.ayahwall.ADHKAR").putExtra("morning", morning);
        return PendingIntent.getBroadcast(c, morning ? 2 : 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static long next(int minutes) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, minutes / 60); cal.set(Calendar.MINUTE, minutes % 60);
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() < System.currentTimeMillis() + 60_000) cal.add(Calendar.DAY_OF_YEAR, 1);
        return cal.getTimeInMillis();
    }

    /** Arms (or cancels) both daily reminders. Inexact on purpose: no exact-alarm permission needed. */
    public static void schedule(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(app, true)); am.cancel(pi(app, false));
        if (Prefs.morningOn(app)) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(Prefs.morningTime(app)), pi(app, true));
        if (Prefs.eveningOn(app)) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(Prefs.eveningTime(app)), pi(app, false));
    }

    public static void post(Context c, boolean morning) {
        channels(c);
        Adhkar.D d = Adhkar.shortOne(c);
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", 2).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 4, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String body = d.t + (d.n > 1 ? "\n(" + d.n + " مرة)" : "");
        androidx.core.app.NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_ADHKAR)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle(morning ? "أذكار الصباح" : "أذكار المساء")
            .setContentText(d.t)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(tap).setAutoCancel(true);
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(morning ? 20 : 21, b.build()); }
        catch (SecurityException ignored) { }
    }
}
