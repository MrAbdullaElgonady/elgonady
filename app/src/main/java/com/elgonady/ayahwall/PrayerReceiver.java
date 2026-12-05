package com.elgonady.ayahwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.os.UserManager;

/** Receives the prayer alarm, the six-hourly safety refresh, and the one-minute test. */
public class PrayerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        PowerManager.WakeLock wl = null;
        try {
            wl = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ayahwall:alarm");
            wl.acquire(60_000L);
        } catch (Throwable ignored) { }
        try {
            String a = i == null ? null : i.getAction();
            boolean locked = false;
            try {
                UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
                locked = um != null && !um.isUserUnlocked();
            } catch (Throwable ignored) { }

            if (PrayerManager.ACTION_TEST.equals(a)) {
                PrayerManager.playTest(c);
            } else if (PrayerManager.ACTION_WATCH.equals(a)) {
                if (locked) PrayerManager.scheduleLocked(c);
                else {
                    PrayerManager.schedule(c);
                    Notifier.schedule(c);
                    NurWidget.schedule(c);
                    Khatma.schedule(c);
                    if (Prefs.needService(c)) UnlockService.start(c);
                }
            } else if (PrayerManager.ACTION_PRAYER.equals(a)) {
                int k = i == null ? -1 : i.getIntExtra("k", -1);
                if (locked) {
                    if (k < 0) k = 0;
                    PrayerManager.notifyLocked(c, k);
                    PrayerManager.scheduleLocked(c);
                } else {
                    if (PPrefs.on(c)) {
                        if (k < 0) k = current(c);
                        if (k >= 0 && PPrefs.prayerOn(c, k)) PrayerManager.notifyPrayer(c, k);
                    }
                    PrayerManager.refreshLocation(c);
                    PrayerManager.schedule(c);
                }
            }
        } catch (Throwable ignored) { }
        finally {
            if (wl != null && wl.isHeld()) { try { wl.release(); } catch (Throwable ignored) { } }
        }
    }

    /** Fallback when the alarm carried no prayer index: the prayer whose time is now (within 15 minutes back). */
    static int current(Context c) {
        long now = System.currentTimeMillis();
        long[] t = PrayerManager.dayMillis(c, 0);
        for (int k = 0; k < 5; k++) {
            long at = t[PPrefs.PRAYER_IDX[k]];
            if (at > 0 && now >= at - 60_000 && now - at < 15 * 60_000) return k;
        }
        return -1;
    }
}
