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
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;

/** Plays the user's own adhan file at prayer time, with a stop button. Started from the prayer alarm. */
public class AdhanService extends Service {
    MediaPlayer mp;

    public static void start(Context c, String prayer) {
        Intent i = new Intent(c, AdhanService.class).putExtra("prayer", prayer);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && "STOP".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        String prayer = i != null ? i.getStringExtra("prayer") : "";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("adhan_play", "تشغيل الأذان", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null); nm.createNotificationChannel(ch);
        }
        PendingIntent stop = PendingIntent.getService(this, 50, new Intent(this, AdhanService.class).setAction("STOP"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent tap = PendingIntent.getActivity(this, 51, new Intent(this, MainActivity.class).putExtra("tab", 3), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, "adhan_play").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت صلاة " + prayer).setContentText("اضغط لإيقاف الأذان")
            .setContentIntent(tap).addAction(0, "إيقاف", stop).setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(60, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(60, n);
        } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }
        try {
            if (mp != null) mp.release();
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(PPrefs.customFile(this).getAbsolutePath());
            mp.setOnCompletionListener(m -> stopSelf());
            mp.setOnErrorListener((m, w, e) -> { stopSelf(); return true; });
            mp.prepare(); mp.start();
        } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() { if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; } super.onDestroy(); }
}
