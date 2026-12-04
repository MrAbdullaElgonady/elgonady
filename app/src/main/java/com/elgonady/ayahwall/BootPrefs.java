package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * A tiny copy of what the prayer alarm needs, kept in device-protected storage.
 * It is readable before the first unlock after a reboot, so a phone that restarts
 * at night still rings Fajr even if nobody unlocks it until morning.
 */
public class BootPrefs {
    static SharedPreferences sp(Context c) {
        Context d = c.createDeviceProtectedStorageContext();
        return d.getSharedPreferences("ayahwall_boot", Context.MODE_PRIVATE);
    }

    /** Called every time the alarm is (re)armed, so the copy is never stale. */
    public static void mirror(Context c) {
        try {
            SharedPreferences.Editor e = sp(c).edit();
            e.putBoolean("pOn", PPrefs.on(c));
            e.putInt("pMethod", PPrefs.method(c));
            e.putInt("pAsr", PPrefs.asr(c));
            e.putInt("pCity", PPrefs.city(c));
            SharedPreferences src = PPrefs.sp(c);
            e.putLong("gLat", src.getLong("gLat", Double.doubleToLongBits(30.0444)));
            e.putLong("gLng", src.getLong("gLng", Double.doubleToLongBits(31.2357)));
            e.putLong("gTime", src.getLong("gTime", 0));
            for (int i = 0; i < 6; i++) e.putInt("adj" + i, PPrefs.adj(c, i));
            for (int k = 0; k < 5; k++) e.putBoolean("pp" + k, PPrefs.prayerOn(c, k));
            e.putInt("sFajr", PPrefs.fajrSound(c));
            e.putInt("sOther", PPrefs.otherSound(c));
            e.apply();
        } catch (Throwable ignored) { }
    }
}
