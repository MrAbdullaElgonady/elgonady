package com.elgonady.ayahwall;

import java.util.Calendar;
import java.util.TimeZone;

/** Own implementation of the standard solar-position prayer time algorithm (same approach and method angles as PrayTimes.org). */
public class PrayerCalc {
    public static final String[] METHODS = {"الهيئة المصرية العامة للمساحة", "رابطة العالم الإسلامي", "أم القرى (مكة)", "جامعة العلوم الإسلامية بكراتشي", "أمريكا الشمالية (ISNA)", "الكويت", "قطر"};
    // fajr angle, isha angle (or minutes after maghrib if isMin)
    static final double[] FAJR = {19.5, 18, 18.5, 18, 15, 18, 18};
    static final double[] ISHA = {17.5, 17, 90, 18, 15, 17.5, 90};
    static final boolean[] ISHA_MIN = {false, false, true, false, false, false, true};
    public static final String[] NAMES = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    // index: 0 fajr 1 sunrise 2 dhuhr 3 asr 4 maghrib 5 isha

    static double rad(double d) { return Math.toRadians(d); }
    static double deg(double r) { return Math.toDegrees(r); }
    static double fix(double a, double b) { a = a - b * Math.floor(a / b); return a < 0 ? a + b : a; }

    /** returns {decl, eqt} at julian date jd */
    static double[] sun(double jd) {
        double D = jd - 2451545.0;
        double g = fix(357.529 + 0.98560028 * D, 360);
        double q = fix(280.459 + 0.98564736 * D, 360);
        double L = fix(q + 1.915 * Math.sin(rad(g)) + 0.020 * Math.sin(rad(2 * g)), 360);
        double e = 23.439 - 0.00000036 * D;
        double ra = deg(Math.atan2(Math.cos(rad(e)) * Math.sin(rad(L)), Math.cos(rad(L)))) / 15;
        double eqt = q / 15 - fix(ra, 24);
        if (eqt > 12) eqt -= 24; if (eqt < -12) eqt += 24;
        double decl = deg(Math.asin(Math.sin(rad(e)) * Math.sin(rad(L))));
        return new double[]{decl, eqt};
    }

    static double angleTime(double angle, double t, double jdBase, double lat, boolean ccw) {
        double[] s = sun(jdBase + t / 24);
        double dec = s[0];
        double dh = 12 - s[1];
        double v = (-Math.sin(rad(angle)) - Math.sin(rad(dec)) * Math.sin(rad(lat))) / (Math.cos(rad(dec)) * Math.cos(rad(lat)));
        if (v > 1 || v < -1) return Double.NaN;
        double T = deg(Math.acos(v)) / 15;
        return ccw ? -T : T;
    }

    /**
     * Times for the given local date as hours (local time), index per NAMES; NaN if not computable.
     * @param asrHanafi false = Shafi/Maliki/Hanbali (shadow 1x), true = Hanafi (2x)
     * @param adj manual minute adjustments per NAMES index
     */
    public static double[] times(int y, int m, int d, double lat, double lng, double tz, int method, boolean asrHanafi, int[] adj) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear(); c.set(y, m, d, 0, 0, 0);
        double jd = c.getTimeInMillis() / 86400000.0 + 2440587.5 - lng / (15 * 24.0);
        double[] s0 = sun(jd + 0.5);
        double dhuhr = 12 + tz - lng / 15 - s0[1];
        // refine each event with sun position at its own time
        double base = dhuhr;
        double[] s = sun(jd + dhuhr / 24);
        dhuhr = 12 + tz - lng / 15 - s[1];
        double sr = dhuhr + angleTime(0.833, 6, jd, lat, true);
        double ss = dhuhr + angleTime(0.833, 18, jd, lat, false);
        double fj = dhuhr + angleTime(FAJR[method], 5, jd, lat, true);
        double is = ISHA_MIN[method] ? ss + ISHA[method] / 60 : dhuhr + angleTime(ISHA[method], 18, jd, lat, false);
        double[] sa = sun(jd + 15.0 / 24);
        double factor = asrHanafi ? 2 : 1;
        double asrAngle = -deg(Math.atan(1.0 / (factor + Math.tan(rad(Math.abs(lat - sa[0]))))));
        double as = dhuhr + angleTime(asrAngle, 15, jd, lat, false);
        // high latitude fallback: night portion 1/7
        if (!Double.isNaN(sr) && !Double.isNaN(ss)) {
            double night = fix(sr - ss, 24);
            if (Double.isNaN(fj)) fj = sr - night / 7;
            if (Double.isNaN(is) && !ISHA_MIN[method]) is = ss + night / 7;
        }
        double[] r = {fj, sr, dhuhr, as, ss, is};
        for (int i = 0; i < 6; i++) if (!Double.isNaN(r[i])) r[i] = fix(r[i] + (adj != null ? adj[i] : 0) / 60.0 + 0.5 / 60, 24); // round to nearest minute
        return r;
    }

    /** Great-circle bearing to the Kaaba (21.4225N, 39.8262E), degrees clockwise from true north. */
    public static double qibla(double lat, double lng) {
        double kl = rad(21.4225), kg = rad(39.8262), la = rad(lat), dg = kg - rad(lng);
        double y = Math.sin(dg) * Math.cos(kl);
        double x = Math.cos(la) * Math.sin(kl) - Math.sin(la) * Math.cos(kl) * Math.cos(dg);
        return fix(deg(Math.atan2(y, x)), 360);
    }
}
