package com.elgonady.ayahwall;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.util.Calendar;

/** Khatma plan: a target in days, a daily portion in pages that is recalculated every day (no streaks, no guilt). Reminder is off by default. */
public class Khatma extends BroadcastReceiver {
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("khatma", Context.MODE_PRIVATE); }
    public static long end(Context c) { return sp(c).getLong("end", 0); }
    public static int done(Context c) { return sp(c).getInt("done", 0); }
    public static void setDone(Context c, int d) { sp(c).edit().putInt("done", d).remove("day").apply(); }
    public static boolean remind(Context c) { return sp(c).getBoolean("remind", false); }
    public static void setRemind(Context c, boolean v) { sp(c).edit().putBoolean("remind", v).apply(); schedule(c); }
    public static void clear(Context c) { sp(c).edit().clear().apply(); schedule(c); }
    static int today() { Calendar k = Calendar.getInstance(); return k.get(Calendar.YEAR) * 1000 + k.get(Calendar.DAY_OF_YEAR); }
    public static boolean markedToday(Context c) { return sp(c).getInt("day", 0) == today(); }

    public static void start(Context c, int days) {
        long e = System.currentTimeMillis() + (days - 1) * 86400000L + 3600_000L;
        sp(c).edit().putLong("end", e).putInt("done", 0).remove("day").apply();
    }
    public static int daysLeft(Context c) {
        long e = end(c); long d = (e - System.currentTimeMillis()) / 86400000L + 1; return (int) Math.max(1, d);
    }
    /** Pages for today: what is left spread over the days left (so a missed day just spreads out, no guilt). */
    public static int portion(Context c) {
        int left = MushafData.pages() - done(c); if (left <= 0) return 0;
        return (int) Math.ceil(left / (double) daysLeft(c));
    }
    public static void markDone(Context c, int pages) { sp(c).edit().putInt("done", Math.min(MushafData.pages(), done(c) + pages)).putInt("day", today()).apply(); }

    /** Minutes after midnight for the daily reminder; 8 pm until the user picks another time. */
    public static int remindMin(Context c) { return sp(c).getInt("remindMin", 20 * 60); }
    public static void setRemindMin(Context c, int minutes) {
        sp(c).edit().putInt("remindMin", Math.max(0, Math.min(23 * 60 + 59, minutes))).apply();
        schedule(c);
    }

    static PendingIntent pi(Context c) { return PendingIntent.getBroadcast(c, 31, new Intent(c, Khatma.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }

    /** The next time the reminder should fire. */
    public static long nextAt(Context c) {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, remindMin(c) / 60);
        k.set(Calendar.MINUTE, remindMin(c) % 60);
        k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= System.currentTimeMillis() + 30_000L) k.add(Calendar.DAY_OF_YEAR, 1);
        return k.getTimeInMillis();
    }

    /**
     * One alarm at the time the user chose; the receiver arms tomorrow's as soon as it fires, so the
     * reminder survives reboots (BootReceiver), updates and timezone changes like the prayer alarms.
     */
    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c));
        if (!remind(c) || end(c) == 0) return;
        long at = nextAt(c);
        try {
            if (PrayerManager.canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c));
        } catch (SecurityException e) {
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c)); } catch (Throwable ignored) { }
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        try {
            if (!remind(c) || markedToday(c) || done(c) >= MushafData.pages()) return;
            MushafData.load(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) { NotificationChannel ch = new NotificationChannel("khatma", "نور · الختمة", NotificationManager.IMPORTANCE_LOW); ch.setShowBadge(false); nm.createNotificationChannel(ch); }
            PendingIntent tap = PendingIntent.getActivity(c, 32, new Intent(c, MushafActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            int p = portion(c);
            Notification n = new NotificationCompat.Builder(c, "khatma").setSmallIcon(R.drawable.ic_nur_notify).setColor(0xFF3A5428).setContentTitle("ورد النهارده")
                .setContentText(MushafData.ar(p) + " صفحة، من صفحة " + MushafData.ar(done(c) + 1)).setContentIntent(tap).setAutoCancel(true).setSilent(true).setPriority(NotificationCompat.PRIORITY_LOW).build();
            nm.notify(33, n);
        } catch (Throwable ignored) { } finally {
            try { schedule(c); } catch (Throwable ignored) { } // tomorrow's reminder
        }
    }
}
