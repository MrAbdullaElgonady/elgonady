package com.elgonady.ayahwall;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import java.util.Calendar;
import java.util.TimeZone;

public class PrayerManager {
    public static final String ACTION_PRAYER = "com.elgonady.ayahwall.PRAYER";
    public static final String ACTION_TEST = "com.elgonady.ayahwall.PRAYER_TEST";
    public static final String ACTION_WATCH = "com.elgonady.ayahwall.PRAYER_WATCH";
    /** Silent channel for the "stop the adhan" notification; the sound itself comes from AdhanService. */
    public static final String CH_ALERT = "prayer_alert";

    public static final class Next { public int prayer; public long at; public Next(int p, long a) { prayer = p; at = a; } }

    /** Everything a schedule needs, read either from normal prefs or from the device-protected copy. */
    public static final class Cfg {
        public boolean on; public double lat, lng; public int method; public boolean asr;
        public final int[] adj = new int[6]; public final boolean[] p5 = new boolean[5];

        static Cfg of(SharedPreferences sp) {
            Cfg g = new Cfg();
            g.on = sp.getBoolean("pOn", false);
            g.method = sp.getInt("pMethod", 0);
            g.asr = sp.getInt("pAsr", 0) == 1;
            int city = sp.getInt("pCity", 0);
            boolean gps = sp.getLong("gTime", 0) > 0;
            if (city < 0 && gps) {
                g.lat = Double.longBitsToDouble(sp.getLong("gLat", Double.doubleToLongBits(30.0444)));
                g.lng = Double.longBitsToDouble(sp.getLong("gLng", Double.doubleToLongBits(31.2357)));
            } else {
                int i = city < 0 ? 0 : city;
                if (i >= Cities.LL.length) i = 0;
                g.lat = Cities.LL[i][0]; g.lng = Cities.LL[i][1];
            }
            for (int i = 0; i < 6; i++) g.adj[i] = sp.getInt("adj" + i, 0);
            for (int k = 0; k < 5; k++) g.p5[k] = sp.getBoolean("pp" + k, true);
            return g;
        }

        public static Cfg from(Context c) { return of(PPrefs.sp(c)); }
        /** For a phone that has not been unlocked yet after a reboot. */
        public static Cfg fromBoot(Context c) { return of(BootPrefs.sp(c)); }
    }

    /** Times for a day offset from today: millis per PrayerCalc index (0 if not computable). */
    public static long[] dayMillis(Context c, int dayOffset) { return dayMillis(Cfg.from(c), dayOffset); }

    public static long[] dayMillis(Cfg g, int dayOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, dayOffset);
        double tz = TimeZone.getDefault().getOffset(cal.getTimeInMillis()) / 3600000.0;
        double[] t = PrayerCalc.times(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), g.lat, g.lng, tz,
            g.method, g.asr, g.adj);
        long[] r = new long[6];
        for (int i = 0; i < 6; i++) {
            if (Double.isNaN(t[i])) { r[i] = 0; continue; }
            Calendar x = (Calendar) cal.clone();
            x.set(Calendar.HOUR_OF_DAY, 0); x.set(Calendar.MINUTE, 0); x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0);
            int mins = (int) Math.floor(t[i] * 60);
            x.add(Calendar.MINUTE, mins);
            r[i] = x.getTimeInMillis();
        }
        return r;
    }

    /** Next of the five prayers (fard) strictly after now, regardless of the alarm toggles. */
    public static Next next(Context c, boolean onlyEnabled) { return next(Cfg.from(c), onlyEnabled); }

    public static Next next(Cfg g, boolean onlyEnabled) {
        long now = System.currentTimeMillis();
        for (int d = 0; d < 3; d++) {
            long[] t = dayMillis(g, d);
            for (int k = 0; k < 5; k++) {
                if (onlyEnabled && !g.p5[k]) continue;
                long at = t[PPrefs.PRAYER_IDX[k]];
                if (at > now + 1000) return new Next(k, at);
            }
        }
        return null;
    }

    static PendingIntent pi(Context c) {
        Intent i = new Intent(c, PrayerReceiver.class).setAction(ACTION_PRAYER);
        return PendingIntent.getBroadcast(c, 30, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent showPi(Context c) {
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", 3)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 31, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        try { return ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms(); }
        catch (Throwable t) { return false; }
    }

    /**
     * Arms the next enabled prayer and a six-hourly safety refresh. The receiver re-arms after every fire,
     * so there is never more than one prayer alarm waiting.
     */
    public static void schedule(Context ctx) {
        Context c = ctx.getApplicationContext();
        BootPrefs.mirror(c);
        arm(c, Cfg.from(c));
        PrayerWidget.updateAll(c);
    }

    /** Same, from the device-protected copy: used right after a reboot before the first unlock. */
    public static void scheduleLocked(Context c) { arm(c.getApplicationContext(), Cfg.fromBoot(c)); }

    static void arm(Context c, Cfg g) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c));
        armWatch(c);
        if (!g.on) return;
        Next n = next(g, true);
        if (n == null) return;
        Intent i = new Intent(c, PrayerReceiver.class).setAction(ACTION_PRAYER)
            .putExtra("k", n.prayer).putExtra("at", n.at);
        PendingIntent p = PendingIntent.getBroadcast(c, 30, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (canExact(c)) am.setAlarmClock(new AlarmManager.AlarmClockInfo(n.at, showPi(c)), p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, p);
        } catch (SecurityException e) {
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, p); } catch (Throwable ignored) { }
        } catch (Throwable ignored) { }
    }

    /**
     * A quiet six-hourly wake that re-arms everything. It never shows anything; it only exists so a
     * missed boot broadcast or an OEM cleanup cannot leave the app with no alarm at all.
     */
    static void armWatch(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(c, PrayerReceiver.class).setAction(ACTION_WATCH);
            PendingIntent p = PendingIntent.getBroadcast(c, 34, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.cancel(p);
            long at = System.currentTimeMillis() + 6 * 3600_000L;
            if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (Throwable ignored) { }
    }

    /** A real alarm a minute from now, so the user can swipe the app away and hear what Fajr will do. */
    public static void testIn(Context c, int seconds) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, PrayerReceiver.class).setAction(ACTION_TEST);
        PendingIntent p = PendingIntent.getBroadcast(c, 33, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        long at = System.currentTimeMillis() + seconds * 1000L;
        try {
            if (canExact(c)) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, showPi(c)), p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (SecurityException e) {
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); } catch (Throwable ignored) { }
        } catch (Throwable ignored) { }
    }

    /** Best-effort refresh from the last known location (only when the user chose GPS and granted permission). */
    public static void refreshLocation(Context c) {
        if (PPrefs.city(c) >= 0) return;
        if (c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
            && c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        try {
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            Location best = null;
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null) {
                double[] old = PPrefs.location(c);
                float[] d = new float[1];
                Location.distanceBetween(old[0], old[1], best.getLatitude(), best.getLongitude(), d);
                if (!PPrefs.hasGps(c) || d[0] > 5000) { PPrefs.setGps(c, best.getLatitude(), best.getLongitude()); schedule(c); }
            }
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------ notifications

    static String channelId(int sound) { return "prayer_" + (PPrefs.SOUND_KEYS[sound].isEmpty() ? "default" : PPrefs.SOUND_KEYS[sound]); }

    public static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel silent = new NotificationChannel(CH_ALERT, "نور · تنبيه الصلاة", NotificationManager.IMPORTANCE_HIGH);
        silent.setSound(null, null);
        silent.enableVibration(false);
        nm.createNotificationChannel(silent);
        for (int s = 0; s < PPrefs.SOUNDS.length; s++) {
            NotificationChannel ch = new NotificationChannel(channelId(s), "نور · مواقيت الصلاة: " + PPrefs.SOUNDS[s], NotificationManager.IMPORTANCE_HIGH);
            if (s == PPrefs.CUSTOM) ch.setSound(null, null);
            else if (!PPrefs.SOUND_KEYS[s].isEmpty()) {
                Uri u = Uri.parse("android.resource://" + c.getPackageName() + "/raw/" + PPrefs.SOUND_KEYS[s]);
                ch.setSound(u, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            }
            nm.createNotificationChannel(ch);
        }
    }

    public static String fmt(long ms) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(ms);
        int h = c.get(Calendar.HOUR_OF_DAY), m = c.get(Calendar.MINUTE);
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return h12 + ":" + (m < 10 ? "0" : "") + m + (h >= 12 ? " م" : " ص");
    }

    /** Res key for a sound index, or null when the sound is the plain notification default. */
    public static String resKey(int snd) {
        if (snd < 0 || snd >= PPrefs.SOUND_KEYS.length) return null;
        String k = PPrefs.SOUND_KEYS[snd];
        return k.isEmpty() ? null : k;
    }

    static void post(Context c, int k, String channel) {
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", 3).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 32, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_nur_notify).setColor(0xFF3A5428)
            .setContentTitle("حان وقت صلاة " + PPrefs.PRAYERS[k])
            .setContentText(PPrefs.locationName(c))
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(tap).setAutoCancel(true);
        if (Build.VERSION.SDK_INT < 26 && !PPrefs.SOUND_KEYS[k == 0 ? PPrefs.fajrSound(c) : PPrefs.otherSound(c)].isEmpty()) {
            int s = k == 0 ? PPrefs.fajrSound(c) : PPrefs.otherSound(c);
            String key = resKey(s);
            if (key != null) b.setSound(Uri.parse("android.resource://" + c.getPackageName() + "/raw/" + key));
        }
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(40 + k, b.build()); }
        catch (Throwable ignored) { }
    }

    /**
     * Prayer time: the adhan is played by AdhanService (started here, from the alarm), and the
     * notification is silent so the sound never plays twice.
     */
    public static void notifyPrayer(Context c, int k) {
        channels(c);
        int snd = k == 0 ? PPrefs.fajrSound(c) : PPrefs.otherSound(c);
        boolean custom = snd == PPrefs.CUSTOM && PPrefs.customFile(c).exists();
        String key = custom ? null : resKey(snd);
        boolean played = false;
        if (custom || key != null) played = AdhanService.start(c, PPrefs.PRAYERS[k], key, custom);
        post(c, k, played ? CH_ALERT : channelId(snd));
    }

    /** Before the first unlock: built-in sounds only (the user's own file lives in encrypted storage). */
    public static void notifyLocked(Context c, int k) {
        channels(c);
        if (k < 0 || k > 4) k = 0;
        SharedPreferences sp = BootPrefs.sp(c);
        int snd = k == 0 ? sp.getInt("sFajr", 1) : sp.getInt("sOther", 0);
        String key = resKey(snd);
        if (key == null) key = resKey(0);
        boolean played = key != null && AdhanService.start(c, PPrefs.PRAYERS[k], key, false);
        try { post(c, k, played ? CH_ALERT : channelId(0)); } catch (Throwable ignored) { }
    }

    /** Sound used by the one-minute test: whatever Fajr will actually play. */
    public static int testSound(Context c) {
        int snd = PPrefs.fajrSound(c);
        if (snd == PPrefs.CUSTOM && !PPrefs.customFile(c).exists()) snd = 0;
        return snd;
    }

    public static void playTest(Context c) {
        channels(c);
        int snd = testSound(c);
        boolean custom = snd == PPrefs.CUSTOM;
        String key = custom ? null : resKey(snd);
        boolean played = (custom || key != null) && AdhanService.start(c, "الفجر", key, custom);
        post(c, 0, played ? CH_ALERT : channelId(snd));
    }
}
