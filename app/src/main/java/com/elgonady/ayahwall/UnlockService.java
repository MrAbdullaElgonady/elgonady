package com.elgonady.ayahwall;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Changes the wallpaper on every lock or unlock. The next image is always pre-rendered, so the change itself is just setBitmap. */
public class UnlockService extends Service {
    ExecutorService ex = Executors.newSingleThreadExecutor();
    volatile Bitmap next;
    boolean registered;

    final BroadcastReceiver rec = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_USER_PRESENT.equals(a)) { Remembrance.maybeShow(c); armRepeat(); }
            if (Intent.ACTION_SCREEN_OFF.equals(a)) { rh.removeCallbacks(repeat); Remembrance.dismiss(c); }
            if (!Prefs.unlockOn(c)) return;
            int ev = Prefs.unlockEvent(c);
            if ((ev == 0 && Intent.ACTION_SCREEN_OFF.equals(a)) || (ev == 1 && Intent.ACTION_USER_PRESENT.equals(a))) change();
        }
    };

    final android.os.Handler rh = new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable repeat = new Runnable() { @Override public void run() {
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        if (Prefs.rOn(UnlockService.this) && pm.isInteractive()) { Remembrance.show(UnlockService.this, true); armRepeat(); }
    } };

    void armRepeat() {
        rh.removeCallbacks(repeat);
        int m = Prefs.R_REP_MIN[Prefs.rRepeat(this)];
        if (Prefs.rOn(this) && m > 0) rh.postDelayed(repeat, m * 60_000L);
    }

    public static void start(Context c) {
        Intent i = new Intent(c, UnlockService.class);
        try { ContextCompat.startForegroundService(c, i); } catch (Exception ignored) { }
    }

    public static void stop(Context c) { c.stopService(new Intent(c, UnlockService.class)); }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Notifier.channels(this);
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(this, 5, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, Notifier.CH_SERVICE)
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle(Prefs.unlockOn(this) ? "نور: تغيير الخلفية مع القفل شغّال" : "نور: التذكرة عند فتح الموبايل شغّالة")
            .setContentIntent(tap).setOngoing(true).setPriority(NotificationCompat.PRIORITY_MIN).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(7, n);
        if (!registered) {
            IntentFilter f = new IntentFilter(); f.addAction(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(rec, f);
            registered = true;
        }
        if (Prefs.unlockOn(this)) prepare();
        return START_STICKY;
    }

    void prepare() {
        ex.execute(() -> {
            if (next != null) return;
            try { next = Applier.build(this, null); } catch (Throwable ignored) { }
        });
    }

    void change() {
        if (!Prefs.unlockOn(this)) return;
        final long gapMs = Prefs.GAP_SECONDS[Prefs.unlockGap(this)] * 1000L;
        ex.execute(() -> {
            if (System.currentTimeMillis() - Prefs.last(this) < gapMs) return;
            try {
                Bitmap b = next; next = null;
                if (b == null) b = Applier.build(this, null);
                Applier.set(this, b);
                b.recycle();
            } catch (Throwable ignored) { }
            try { next = Applier.build(this, null); } catch (Throwable ignored) { }
        });
    }

    @Override public void onDestroy() {
        rh.removeCallbacks(repeat);
        if (registered) { try { unregisterReceiver(rec); } catch (Exception ignored) { } registered = false; }
        ex.shutdownNow();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
