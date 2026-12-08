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
import android.media.AudioFocusRequest;
import android.media.AudioManager;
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
    /** The adhan is playing (or just ended): other voices stay quiet so nothing talks over it. */
    static volatile long busyUntil;
    static final long GRACE_MS = 10_000L;
    public static boolean busy() { return System.currentTimeMillis() < busyUntil; }
    static void hold(long ms) { busyUntil = Math.max(busyUntil, System.currentTimeMillis() + ms); }

    MediaPlayer mp;
    AudioManager am;
    AudioFocusRequest fr;
    PowerManager.WakeLock wl;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable cap = new Runnable() { @Override public void run() { stopSelf(); } };
    final AudioManager.OnAudioFocusChangeListener focus = change -> {
        // A call or another app taking the sound: stop cleanly instead of talking over it.
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) h.post(this::stopSelf);
    };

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
            NotificationChannel ch = new NotificationChannel(CH, "نور · تشغيل الأذان", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null); ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent stop = PendingIntent.getService(this, 50, new Intent(this, AdhanService.class).setAction("STOP"),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent tap = PendingIntent.getActivity(this, 51, new Intent(this, MainActivity.class).putExtra("tab", 3),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, CH).setSmallIcon(R.drawable.ic_nur_notify).setColor(0xFF3A5428)
            .setContentTitle("حان وقت صلاة " + prayer).setContentText("اضغط لإيقاف الأذان")
            .setContentIntent(tap).addAction(0, "إيقاف", stop).setOngoing(true).setSilent(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(60, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(60, n);
        } catch (Throwable e) { stopSelf(); return START_NOT_STICKY; }

        hold(5_000L);
        try {
            am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) {
                AudioAttributes aa = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
                fr = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(aa).setOnAudioFocusChangeListener(focus).build();
                am.requestAudioFocus(fr);
            } else am.requestAudioFocus(focus, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        } catch (Throwable ignored) { }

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
            mp.setOnPreparedListener(m -> {
                try {
                    hold(Math.max(3_000L, m.getDuration() + 1_500L));
                    m.start();
                } catch (Throwable t) { stopSelf(); }
            });
            mp.setOnCompletionListener(m -> stopSelf());
            mp.setOnErrorListener((m, w, e) -> { stopSelf(); return true; });
            mp.prepareAsync();
            h.postDelayed(cap, 6 * 60_000L);
        } catch (Throwable e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        busyUntil = System.currentTimeMillis() + GRACE_MS; // a short quiet window after the adhan
        try {
            if (am != null) {
                if (Build.VERSION.SDK_INT >= 26 && fr != null) am.abandonAudioFocusRequest(fr);
                else am.abandonAudioFocus(focus);
            }
        } catch (Throwable ignored) { }
        fr = null; am = null;
        h.removeCallbacks(cap);
        if (mp != null) { try { mp.stop(); } catch (Throwable ignored) { } try { mp.release(); } catch (Throwable ignored) { } mp = null; }
        if (wl != null && wl.isHeld()) { try { wl.release(); } catch (Throwable ignored) { } }
        wl = null;
        super.onDestroy();
    }
}
