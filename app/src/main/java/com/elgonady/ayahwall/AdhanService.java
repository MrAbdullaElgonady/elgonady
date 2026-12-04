package com.elgonady.ayahwall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import androidx.core.app.NotificationCompat;

/**
 * Plays the adhan. Started from the prayer alarm (a broadcast receiver), never from the UI,
 * so it works with the app swiped away. Holds a wake lock while it plays and stops itself
 * when the clip ends or after six minutes, whichever comes first.
 */
public class AdhanService extends Service {
    static final String CH = "adhan_play";
    MediaPlayer mp;
    PowerManager.WakeLock wl;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable cap = new Runnable() { @Override public void run() { stopSelf(); } };

    /** Returns false when the system refused to start the service, so the caller can fall back to a notification sound. */
    public static boolean start(Context c, String prayer, String resKey, boolean custom) {
        Intent i = new Intent(c, AdhanService.class)
            .putExtra("prayer", prayer).putExtra("key", resKey).putExtra("custom", custom);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
            return true;
        } catch (Throwable t) { return false; }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && "STOP".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        String prayer = i != null ? i.getStringExtra("prayer") : "";
        String key = i != null ? i.getStringExtra("key") : null;
        boolean custom = i != null && i.getBooleanExtra("custom", false);

        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "تشغيل الأذان", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null); ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent stop = PendingIntent.getService(this, 50, new Intent(this, AdhanService.class).setAction("STOP"),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent tap = PendingIntent.getActivity(this, 51, new Intent(this, MainActivity.class).putExtra("tab", 3),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, CH).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت صلاة " + prayer).setContentText("اضغط لإيقاف الأذان")
            .setContentIntent(tap).addAction(0, "إيقاف", stop).setOngoing(true).setSilent(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(60, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(60, n);
        } catch (Throwable e) { stopSelf(); return START_NOT_STICKY; }

        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ayahwall:adhan");
            wl.acquire(6 * 60_000L + 10_000L);
        } catch (Throwable ignored) { }

        try {
            if (mp != null) { mp.release(); mp = null; }
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            if (custom) mp.setDataSource(PPrefs.customFile(this).getAbsolutePath());
            else if (key != null) mp.setDataSource(this, Uri.parse("android.resource://" + getPackageName() + "/raw/" + key));
            else { stopSelf(); return START_NOT_STICKY; }
            mp.setOnPreparedListener(m -> { try { m.start(); } catch (Throwable t) { stopSelf(); } });
            mp.setOnCompletionListener(m -> stopSelf());
            mp.setOnErrorListener((m, w, e) -> { stopSelf(); return true; });
            mp.prepareAsync();
            h.postDelayed(cap, 6 * 60_000L);
        } catch (Throwable e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        h.removeCallbacks(cap);
        if (mp != null) { try { mp.stop(); } catch (Throwable ignored) { } try { mp.release(); } catch (Throwable ignored) { } mp = null; }
        if (wl != null && wl.isHeld()) { try { wl.release(); } catch (Throwable ignored) { } }
        wl = null;
        super.onDestroy();
    }
}
