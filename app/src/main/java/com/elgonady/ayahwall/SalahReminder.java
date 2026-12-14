package com.elgonady.ayahwall;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;

/**
 * تذكير واحد قبل كل صلاة بـ١٥ دقيقة.
 * بيشتغل بس لما «متابعة الصلوات» مفعّلة، ومفيش أي تذكير تاني في التطبيق من هنا.
 * كل تذكير بيظبّط اللي بعده، فمفيش أكتر من تنبيه واحد مستني في أي وقت.
 */
public class SalahReminder {
    public static final String ACTION = "com.elgonady.ayahwall.SALAH_REMIND";
    public static final String CHANNEL = "salah_reminder";
    static final int MIN_BEFORE = 15;

    static PendingIntent pi(Context c) {
        Intent i = new Intent(c, Receiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 41, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** يلغي أي تذكير مستني، ولو المتابعة مفعّلة يظبّط أقرب واحد. */
    public static void schedule(Context ctx) {
        Context c = ctx.getApplicationContext();
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(pi(c));
        if (!SalahLog.on(c)) return;
        long now = System.currentTimeMillis();
        for (int d = 0; d < 3; d++) {
            long[] t = PrayerManager.dayMillis(c, d);
            for (int k = 0; k < 5; k++) {
                long at = t[PPrefs.PRAYER_IDX[k]];
                if (at <= 0) continue;
                long remind = at - MIN_BEFORE * 60000L;
                if (remind <= now + 5000) continue;
                Intent i = new Intent(c, Receiver.class).setAction(ACTION).putExtra("k", k).putExtra("at", at);
                PendingIntent p = PendingIntent.getBroadcast(c, 41, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                try {
                    if (PrayerManager.canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, remind, p);
                    else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, remind, p);
                } catch (Throwable ignored) { }
                return;
            }
        }
    }

    static void notify(Context c, int k, long at) {
        if (k < 0 || k > 4) k = 0;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "تذكير قبل الصلاة", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("تنبيه واحد قبل كل صلاة بربع ساعة");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", 10)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 42, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_nur_notify).setColor(0xFF0B7A48)
            .setContentTitle("فاضل ١٥ دقيقة على " + PPrefs.PRAYERS[k])
            .setContentText(at > 0 ? "وقتها " + PrayerManager.fmt(at) : "نور بيذكّرك بهدوء")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(tap).setAutoCancel(true);
        try { nm.notify(60 + k, b.build()); } catch (Throwable ignored) { }
    }

    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            try { SalahReminder.notify(c, i.getIntExtra("k", 0), i.getLongExtra("at", 0)); } catch (Throwable ignored) { }
            SalahReminder.schedule(c);
        }
    }
}
