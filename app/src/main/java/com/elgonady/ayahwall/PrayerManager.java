package com.elgonady.ayahwall;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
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
    public static final class Next { public int prayer; public long at; public Next(int p, long a) { prayer = p; at = a; } }

    /** Times for a day offset from today: millis per PrayerCalc index (0 if not computable). */
    public static long[] dayMillis(Context c, int dayOffset) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, dayOffset);
        double[] ll = PPrefs.location(c);
        double tz = TimeZone.getDefault().getOffset(cal.getTimeInMillis()) / 3600000.0;
        int[] adj = new int[6];
        for (int i = 0; i < 6; i++) adj[i] = PPrefs.adj(c, i);
        double[] t = PrayerCalc.times(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), ll[0], ll[1], tz,
            PPrefs.method(c), PPrefs.asr(c) == 1, adj);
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
    public static Next next(Context c, boolean onlyEnabled) {
        long now = System.currentTimeMillis();
        for (int d = 0; d < 3; d++) {
            long[] t = dayMillis(c, d);
            for (int k = 0; k < 5; k++) {
                if (onlyEnabled && !PPrefs.prayerOn(c, k)) continue;
                long at = t[PPrefs.PRAYER_IDX[k]];
                if (at > now + 1000) return new Next(k, at);
            }
        }
        return null;
    }

    static PendingIntent pi(Context c) {
        Intent i = new Intent(c, PrayerReceiver.class).setAction("com.elgonady.ayahwall.PRAYER");
        return PendingIntent.getBroadcast(c, 30, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms();
    }

    /** Arms one alarm for the next enabled prayer; the receiver re-arms after each fire. */
    public static void schedule(Context ctx) {
        Context c = ctx.getApplicationContext();
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c));
        PrayerWidget.updateAll(c);
        if (!PPrefs.on(c)) return;
        Next n = next(c, true);
        if (n == null) return;
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", 3).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent show = PendingIntent.getActivity(c, 31, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (canExact(c)) am.setAlarmClock(new AlarmManager.AlarmClockInfo(n.at, show), pi(c));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, pi(c));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, pi(c));
        }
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
        for (int s = 0; s < PPrefs.SOUNDS.length; s++) {
            NotificationChannel ch = new NotificationChannel(channelId(s), "مواقيت الصلاة: " + PPrefs.SOUNDS[s], NotificationManager.IMPORTANCE_HIGH);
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

    public static void notifyPrayer(Context c, int k) {
        channels(c);
        int snd = k == 0 ? PPrefs.fajrSound(c) : PPrefs.otherSound(c);
        if (snd == PPrefs.CUSTOM && !PPrefs.customFile(c).exists()) snd = 0;
        Intent open = new Intent(c, MainActivity.class).putExtra("tab", 3).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 32, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, channelId(snd))
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت صلاة " + PPrefs.PRAYERS[k])
            .setContentText(PPrefs.locationName(c))
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(tap).setAutoCancel(true);
        if (snd == PPrefs.CUSTOM) {
            try { AdhanService.start(c, PPrefs.PRAYERS[k]); } catch (Exception ignored) { }
        } else if (Build.VERSION.SDK_INT < 26 && !PPrefs.SOUND_KEYS[snd].isEmpty())
            b.setSound(Uri.parse("android.resource://" + c.getPackageName() + "/raw/" + PPrefs.SOUND_KEYS[snd]));
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(40 + k, b.build()); }
        catch (SecurityException ignored) { }
    }
}
