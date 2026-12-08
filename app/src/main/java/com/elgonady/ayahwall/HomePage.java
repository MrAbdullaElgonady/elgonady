package com.elgonady.ayahwall;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The home surface, shaped after the new design: the next prayer with the countdown to it,
 * today's two dates, the six times, the qibla direction, and the way to refresh.
 *
 * Every number comes from the places the rest of the app already reads it from
 * (PrayerManager, PPrefs, PrayerCalc), and the one-second tick MainActivity already runs
 * keeps the countdown in step. No timing, scheduling or notification logic lives here.
 */
public class HomePage {
    static final String[] HIJRI = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};

    final MainActivity a;

    TextView heroName, heroTime, heroCount, orbPct, prevLab, nextLab;
    View fillBar, restBar;
    final LinearLayout[] rows = new LinearLayout[6];
    final TextView[] rowNames = new TextView[6];
    final TextView[] rowTimes = new TextView[6];
    final TextView[] rowTags = new TextView[6];
    int lastNext = -2;

    HomePage(MainActivity a) { this.a = a; }

    View build() {
        LinearLayout root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);

        final long[] t = PrayerManager.dayMillis(a, 0);
        final PrayerManager.Next nx = PrayerManager.next(a, false);
        final int border = a.dark ? 0xFF2A3D2A : 0xFFD0DCB8;

        // ---- hero: the next prayer, its time, and how much is left
        LinearLayout hero = a.card();
        hero.setPadding(a.dp(18), a.dp(18), a.dp(18), a.dp(16));
        hero.setBackground(a.round(a.CARD, 22, 1, border));

        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView chip = a.text("●  الصلاة القادمة", 11, a.ACC, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(a.dp(10), a.dp(5), a.dp(10), a.dp(5));
        chip.setBackground(a.round(tint(30), 20, 0, 0));
        col.addView(chip);

        heroName = a.text(nx != null ? PPrefs.PRAYERS[nx.prayer] : "-", 30, a.TXT, true);
        heroName.setPadding(0, a.dp(8), 0, 0);
        col.addView(heroName);

        heroTime = a.text(nx != null ? PrayerManager.fmt(nx.at) : "", 16, a.ACC, true);
        heroTime.setPadding(0, a.dp(2), 0, 0);
        col.addView(heroTime);
        top.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

        orbPct = a.text("0%", 14, Color.WHITE, true);
        orbPct.setGravity(Gravity.CENTER);
        orbPct.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        orbPct.setBackground(a.round(a.ACC, 30, 0, 0));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(a.dp(60), a.dp(60));
        top.addView(orbPct, olp);
        hero.addView(top);

        LinearLayout cdw = new LinearLayout(a);
        cdw.setOrientation(LinearLayout.VERTICAL);
        cdw.setGravity(Gravity.CENTER_HORIZONTAL);
        cdw.setPadding(a.dp(14), a.dp(11), a.dp(14), a.dp(9));
        cdw.setBackground(a.round(tint(22), 16, 1, tint(46)));
        cdw.addView(a.text("متبقي على الأذان", 11, a.SUB, false));
        heroCount = a.text("--:--:--", 26, a.TXT, true);
        heroCount.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        heroCount.setGravity(Gravity.CENTER);
        cdw.addView(heroCount);
        LinearLayout.LayoutParams cdlp = new LinearLayout.LayoutParams(-1, -2);
        cdlp.topMargin = a.dp(12);
        hero.addView(cdw, cdlp);

        LinearLayout track = new LinearLayout(a);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(a.round(tint(30), 3, 0, 0));
        fillBar = new View(a);
        fillBar.setBackground(a.round(a.ACC, 3, 0, 0));
        restBar = new View(a);
        track.addView(fillBar, new LinearLayout.LayoutParams(0, a.dp(6), 0.35f));
        track.addView(restBar, new LinearLayout.LayoutParams(0, a.dp(6), 0.65f));
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(-1, a.dp(6));
        trlp.topMargin = a.dp(10);
        hero.addView(track, trlp);

        LinearLayout pl = new LinearLayout(a);
        pl.setOrientation(LinearLayout.HORIZONTAL);
        pl.setPadding(0, a.dp(8), 0, 0);
        prevLab = a.text("", 11, a.SUB, false);
        nextLab = a.text("", 11, a.SUB, false);
        nextLab.setGravity(Gravity.END);
        pl.addView(prevLab, new LinearLayout.LayoutParams(0, -2, 1f));
        pl.addView(nextLab, new LinearLayout.LayoutParams(0, -2, 1f));
        hero.addView(pl);
        root.addView(hero);

        // ---- today's two dates
        LinearLayout dates = new LinearLayout(a);
        dates.setOrientation(LinearLayout.HORIZONTAL);
        String hj = hijriDate();
        String gr = gregDate();
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = a.dp(10);
        if (hj != null && !gr.isEmpty()) {
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f);
            p1.setMarginEnd(a.dp(5));
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 1f);
            p2.setMarginStart(a.dp(5));
            dates.addView(pill(hj), p1);
            dates.addView(pill(gr), p2);
        } else {
            dates.addView(pill(gr.isEmpty() ? hj : gr), new LinearLayout.LayoutParams(-1, -2));
        }
        root.addView(dates, dlp);

        // ---- the six times, today
        LinearLayout list = a.card();
        list.setPadding(0, a.dp(4), 0, a.dp(4));
        final long now = System.currentTimeMillis();
        for (int i = 0; i < 6; i++) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(a.dp(16), a.dp(11), a.dp(16), a.dp(11));
            rowNames[i] = a.text(PrayerCalc.NAMES[i], 15, a.TXT, false);
            row.addView(rowNames[i], new LinearLayout.LayoutParams(0, -2, 1f));
            rowTags[i] = a.text("القادمة", 10, a.ACC, true);
            rowTags[i].setPadding(a.dp(8), a.dp(3), a.dp(8), a.dp(3));
            rowTags[i].setVisibility(View.GONE);
            row.addView(rowTags[i]);
            rowTimes[i] = a.text(t[i] > 0 ? PrayerManager.fmt(t[i]) : "-", 15, a.TXT, true);
            rowTimes[i].setPadding(a.dp(10), 0, 0, 0);
            row.addView(rowTimes[i]);
            rows[i] = row;
            list.addView(row);
            if (i < 5) {
                View div = new View(a);
                div.setBackgroundColor(tint(24));
                list.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, a.dp(1))));
            }
        }
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.topMargin = a.dp(12);
        root.addView(list, llp);

        // ---- the qibla direction, and the door to the full compass
        final double[] ll = PPrefs.location(a);
        final int qd = (int) Math.round(PrayerCalc.qibla(ll[0], ll[1]));
        LinearLayout q = new LinearLayout(a);
        q.setGravity(Gravity.CENTER_VERTICAL);
        q.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12));
        q.setBackground(a.round(a.CARD, 16, 1, border));
        LinearLayout qcol = new LinearLayout(a);
        qcol.setOrientation(LinearLayout.VERTICAL);
        qcol.addView(a.text("القبلة", 15, a.TXT, true));
        TextView qs = a.text("اتجاه الكعبة · " + qd + "° من الشمال", 11, a.SUB, false);
        qs.setPadding(0, a.dp(2), 0, 0);
        qcol.addView(qs);
        q.addView(qcol, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView deg = a.text(qd + "°", 13, a.ACC, true);
        deg.setGravity(Gravity.CENTER);
        deg.setPadding(a.dp(10), a.dp(6), a.dp(10), a.dp(6));
        deg.setBackground(a.round(tint(30), 12, 0, 0));
        q.addView(deg);
        q.setOnClickListener(v -> a.showTab(3));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(-1, -2);
        qlp.topMargin = a.dp(12);
        root.addView(q, qlp);

        // ---- refresh, through the app's own location and schedule paths
        Button cta = a.button("تحديث المواقيت", true);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, a.dp(52));
        clp.topMargin = a.dp(14);
        root.addView(cta, clp);
        cta.setOnClickListener(v -> {
            PrayerManager.refreshLocation(a);
            PrayerManager.schedule(a);
            a.updateBanner();
            a.showTab(8);
        });

        if (nx != null) {
            long s = Math.max(0, (nx.at - System.currentTimeMillis()) / 1000);
            tick(nx, s, String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
        } else {
            markRows(t, now, null);
        }
        return sv;
    }

    /** The one-second tick MainActivity already runs, pointed at the hero. */
    void tick(PrayerManager.Next n, long secs, String left) {
        if (n == null) return;
        if (heroCount != null) heroCount.setText(left);
        if (heroName != null) heroName.setText(PPrefs.PRAYERS[n.prayer]);
        if (heroTime != null) heroTime.setText(PrayerManager.fmt(n.at));
        long[] t = PrayerManager.dayMillis(a, 0);
        long now = System.currentTimeMillis();
        progress(t, n, now);
        if (n.prayer != lastNext) { lastNext = n.prayer; markRows(t, now, n); }
    }

    /** How far today's cycle has moved between the last time and the next one. */
    void progress(long[] t, PrayerManager.Next n, long now) {
        long prev = 0;
        for (int i = 0; i < 6; i++) if (t[i] > 0 && t[i] < n.at) prev = Math.max(prev, t[i]);
        float frac = 0f;
        if (prev > 0 && n.at > prev) frac = (now - prev) / (float) (n.at - prev);
        if (frac < 0f) frac = 0f;
        if (frac > 1f) frac = 1f;
        if (fillBar != null && fillBar.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams f = (LinearLayout.LayoutParams) fillBar.getLayoutParams();
            f.weight = Math.max(0.02f, frac);
            fillBar.setLayoutParams(f);
        }
        if (restBar != null && restBar.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams r = (LinearLayout.LayoutParams) restBar.getLayoutParams();
            r.weight = Math.max(0.02f, 1f - frac);
            restBar.setLayoutParams(r);
        }
        if (orbPct != null) orbPct.setText(Math.round(frac * 100) + "%");
        if (prevLab != null) prevLab.setText(timeLabel(t, prev));
        if (nextLab != null) nextLab.setText(timeLabel(t, n.at));
    }

    String timeLabel(long[] t, long at) {
        if (at <= 0) return "";
        for (int i = 0; i < 6; i++) if (t[i] == at) return PrayerCalc.NAMES[i] + " " + PrayerManager.fmt(at);
        return PrayerManager.fmt(at);
    }

    /** Which row is the next one, and which times are already behind us. */
    void markRows(long[] t, long now, PrayerManager.Next n) {
        int nextIdx = n == null ? -1 : PPrefs.PRAYER_IDX[n.prayer];
        for (int i = 0; i < 6; i++) {
            boolean isNext = n != null && i == nextIdx && n.at == t[i];
            boolean past = t[i] > 0 && t[i] < now;
            int col = isNext ? a.ACC : (past ? a.SUB : a.TXT);
            if (rowNames[i] != null) rowNames[i].setTextColor(col);
            if (rowTimes[i] != null) rowTimes[i].setTextColor(col);
            if (rowTags[i] != null) {
                rowTags[i].setVisibility(isNext ? View.VISIBLE : View.GONE);
                rowTags[i].setBackground(a.round(tint(34), 10, 0, 0));
            }
            if (rows[i] != null) {
                if (isNext) {
                    rows[i].setBackground(a.round(tint(26), 12, 0, 0));
                } else {
                    rows[i].setBackground(null);
                }
            }
        }
    }

    TextView pill(String s) {
        TextView v = a.text(s, 11, a.TXT, false);
        v.setPadding(a.dp(10), a.dp(9), a.dp(10), a.dp(9));
        v.setBackground(a.round(a.CARD, 12, 1, a.dark ? 0xFF2A3D2A : 0xFFD0DCB8));
        return v;
    }

    /** The accent at a given opacity, so every tint follows the active theme. */
    int tint(int alpha) { return (a.ACC & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24); }

    String gregDate() {
        try { return new SimpleDateFormat("EEEE d MMMM yyyy", new Locale("ar")).format(new Date()); }
        catch (Throwable e) { return ""; }
    }

    /** Today's Hijri date, or null when the platform has no Hijri calendar. */
    String hijriDate() {
        try {
            android.icu.util.Calendar c = android.icu.util.Calendar.getInstance(
                    android.icu.util.TimeZone.getDefault(),
                    android.icu.util.ULocale.forLanguageTag("ar-SA@calendar=islamic-umalqura"));
            c.setTimeInMillis(System.currentTimeMillis());
            int d = c.get(android.icu.util.Calendar.DATE);
            int m = c.get(android.icu.util.Calendar.MONTH);
            int y = c.get(android.icu.util.Calendar.YEAR);
            if (y > 1300 && y < 1600 && m >= 0 && m < 12) return d + " " + HIJRI[m] + " " + y + " هـ";
        } catch (Throwable ignored) { }
        return hijriTabular();
    }

    /** Fallback for a platform without the Umm al-Qura calendar: the tabular Hijri date. */
    String hijriTabular() {
        try {
            java.util.Calendar g = java.util.Calendar.getInstance();
            long now = g.getTimeInMillis();
            long jd = Math.floorDiv(now + g.getZone().getOffset(now), 86_400_000L) + 2440588L;
            long l = jd - 1948440 + 10632;
            long n = (l - 1) / 10631;
            l = l - 10631 * n + 354;
            long j = (Math.floorDiv(10985 - l, 5316) * Math.floorDiv(50 * l, 17719))
                    + (Math.floorDiv(l, 5670) * Math.floorDiv(43 * l, 15238));
            l = l - Math.floorDiv(30 - j, 15) * Math.floorDiv(17719 * j, 50)
                    - Math.floorDiv(j, 16) * Math.floorDiv(15238 * j, 43) + 29;
            long m = Math.floorDiv(24 * l, 709);
            long d = l - Math.floorDiv(709 * m, 24);
            long y = 30 * n + j - 30;
            if (y < 1300 || y > 1600 || m < 1 || m > 12) return null;
            return d + " " + HIJRI[(int) (m - 1)] + " " + y + " هـ";
        } catch (Throwable e) { return null; }
    }
}
