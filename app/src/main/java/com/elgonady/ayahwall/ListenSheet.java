package com.elgonady.ayahwall;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شيت «الاستماع للقرآن»: اختيار القارئ، الجودة، سورة واحدة بس، وتنزيل السورة للأوفلاين
 * مع المساحة المستخدمة ومسح التنزيلات.
 */
public class ListenSheet {

    public static void show(final Activity a, final int surah) {
        if (a == null || a.isFinishing()) return;
        final boolean dark = Prefs.dark(a);
        final int ink = dark ? 0xFFEAF6F0 : 0xFF0F2A20;
        final int sub = dark ? 0xFFA9C4B7 : 0xFF4B6B5E;
        final int acc = dark ? 0xFF8FE7C0 : 0xFF06553A;
        final int card = dark ? 0xFF102A20 : 0xFFF3FBF7;
        final int line = dark ? 0xFF1C3A2C : 0xFFD3E9DF;

        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(a, 18), dp(a, 10), dp(a, 18), dp(a, 18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xFF0A1B15 : 0xFFFFFFFF);
        bg.setCornerRadii(new float[]{dp(a, 22), dp(a, 22), dp(a, 22), dp(a, 22), 0, 0, 0, 0});
        box.setBackground(bg);

        TextView t = new TextView(a);
        t.setText("الاستماع للقرآن");
        t.setTextSize(17);
        t.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        t.setTextColor(ink);
        t.setPadding(0, dp(a, 14), 0, dp(a, 4));
        box.addView(t);

        String[] names = Ayat.surahNames(a);
        String sName = names != null && surah >= 1 && surah <= 114 ? names[surah - 1] : "";

        // ---- مؤقت النوم
        final int sl = Prefs.qSleep(a);
        final boolean surend = Prefs.qStopSurah(a);
        box.addView(label(a, sl > 0 ? ("مؤقت النوم: " + MushafData.ar(sl) + " دقيقة") : (surend ? "مؤقت النوم: آخر السورة" : "مؤقت النوم"), sub));
        LinearLayout sleep = new LinearLayout(a);
        sleep.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int[] mins = {0, 15, 30, 60};
        String[] mlab = {"مقفول", "١٥ د", "٣٠ د", "٦٠ د"};
        for (int i = 0; i < mins.length; i++) {
            final int mv = mins[i];
            TextView c = chip(a, mlab[i], sl == mv && !surend, acc, sub, card, line);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 38), 1f);
            if (i > 0) lp.setMarginStart(dp(a, 6));
            sleep.addView(c, lp);
            c.setOnClickListener(v -> { QuranService.setStopAtSurahEnd(a, false); QuranService.setSleep(a, mv); d.dismiss(); show(a, surah); });
        }
        box.addView(sleep);
        LinearLayout su = new LinearLayout(a);
        su.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView sc = chip(a, "آخر السورة", surend, acc, sub, card, line);
        su.addView(sc, new LinearLayout.LayoutParams(0, dp(a, 36), 1f));
        sc.setOnClickListener(v -> { QuranService.setSleep(a, 0); QuranService.setStopAtSurahEnd(a, !surend); d.dismiss(); show(a, surah); });
        box.addView(su);

        // ---- كمّل من حيث وقفت
        final int last = QuranService.resumeIndex(a);
        if (last >= 0 && MushafData.all != null) {
            Ayat.A x = MushafData.all.get(last);
            LinearLayout rc = new LinearLayout(a);
            rc.setOrientation(LinearLayout.VERTICAL);
            rc.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            GradientDrawable rbg = new GradientDrawable();
            rbg.setColor(dark ? 0xFF12352A : 0xFFE8F6EF);
            rbg.setCornerRadius(dp(a, 14));
            rc.setBackground(rbg);
            rc.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10));
            TextView rt = new TextView(a);
            rt.setText("كمّل من حيث وقفت");
            rt.setTextSize(14);
            rt.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
            rt.setTextColor(ink);
            rc.addView(rt);
            TextView rs = new TextView(a);
            rs.setText("سورة " + x.s + " · آية " + MushafData.ar(x.a));
            rs.setTextSize(11.5f);
            rs.setTextColor(sub);
            rs.setPadding(0, dp(a, 2), 0, 0);
            rc.addView(rs);
            rc.setOnClickListener(v -> { d.dismiss(); QuranService.play(a, last); });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.topMargin = dp(a, 10);
            box.addView(rc, rlp);
        }

        // ---- القارئ
        box.addView(label(a, "القارئ", sub));
        LinearLayout rec = new LinearLayout(a);
        rec.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String cur = Prefs.qReciter(a);
        for (int i = 0; i < QuranAudio.RECITERS.length; i++) {
            final String id = QuranAudio.RECITERS[i];
            TextView c = chip(a, QuranAudio.RECITER_NAMES[i], id.equals(cur), acc, sub, card, line);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 38), 1f);
            if (i > 0) lp.setMarginStart(dp(a, 6));
            rec.addView(c, lp);
            c.setOnClickListener(v -> { Prefs.setQReciter(a, id); d.dismiss(); show(a, surah); });
        }
        box.addView(rec);

        // ---- الجودة
        box.addView(label(a, "الجودة", sub));
        LinearLayout q = new LinearLayout(a);
        q.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int qc = Prefs.qQuality(a);
        String[] qs = {"١٢٨ (أحسن صوت)", "٦٤ (توفير بيانات)"};
        int[] qv = {128, 64};
        for (int i = 0; i < qv.length; i++) {
            final int val = qv[i];
            TextView c = chip(a, qs[i], qc == val, acc, sub, card, line);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 38), 1f);
            if (i > 0) lp.setMarginStart(dp(a, 6));
            q.addView(c, lp);
            c.setOnClickListener(v -> { Prefs.setQQuality(a, val); d.dismiss(); show(a, surah); });
        }
        box.addView(q);

        // ---- سورة واحدة بس
        LinearLayout one = new LinearLayout(a);
        one.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        one.setGravity(Gravity.CENTER_VERTICAL);
        one.setPadding(0, dp(a, 12), 0, dp(a, 4));
        TextView ol = new TextView(a);
        ol.setText("سورة واحدة بس");
        ol.setTextSize(14);
        ol.setTextColor(ink);
        ol.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        one.addView(ol, new LinearLayout.LayoutParams(0, -2, 1f));
        final boolean single = Prefs.qSingle(a);
        TextView ot = chip(a, single ? "مفعّل" : "مقفول", single, acc, sub, card, line);
        one.addView(ot, new LinearLayout.LayoutParams(dp(a, 84), dp(a, 34)));
        ot.setOnClickListener(v -> { Prefs.setQSingle(a, !single); d.dismiss(); show(a, surah); });
        box.addView(one);

        // ---- التكرار
        final int rm = Prefs.qRepeatMode(a), rc2 = Prefs.qRepeatCount(a);
        box.addView(label(a, rm == 0 ? "التكرار" : ("التكرار: " + (rm == 1 ? "الآية" : "السورة")
                + " · " + (rc2 == 0 ? "مستمر" : MushafData.ar(rc2) + (rc2 == 1 ? " مرة" : " مرات"))), sub));
        LinearLayout rmode = new LinearLayout(a);
        rmode.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] ml = {"مقفول", "الآية", "السورة"};
        for (int i = 0; i < 3; i++) {
            final int mv = i;
            TextView c = chip(a, ml[i], rm == mv, acc, sub, card, line);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 38), 1f);
            if (i > 0) lp.setMarginStart(dp(a, 6));
            rmode.addView(c, lp);
            c.setOnClickListener(v -> { Prefs.setQRepeatMode(a, mv); d.dismiss(); show(a, surah); });
        }
        box.addView(rmode);
        LinearLayout rcnt = new LinearLayout(a);
        rcnt.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int[] cvals = {1, 3, 5, 0};
        String[] clab = {"مرة", "٣", "٥", "مستمر"};
        for (int i = 0; i < cvals.length; i++) {
            final int cv = cvals[i];
            TextView c = chip(a, clab[i], rc2 == cv, acc, sub, card, line);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 36), 1f);
            if (i > 0) lp.setMarginStart(dp(a, 6));
            rcnt.addView(c, lp);
            c.setOnClickListener(v -> {
                Prefs.setQRepeatCount(a, cv);
                if (Prefs.qRepeatMode(a) == 0) Prefs.setQRepeatMode(a, 1);
                d.dismiss(); show(a, surah);
            });
        }
        box.addView(rcnt);

        // ---- تنزيل السورة
        box.addView(label(a, "السورة الحالية: " + sName, sub));
        LinearLayout dl = new LinearLayout(a);
        dl.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        dl.setGravity(Gravity.CENTER_VERTICAL);
        dl.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        GradientDrawable dbg = new GradientDrawable();
        dbg.setColor(card);
        dbg.setCornerRadius(dp(a, 14));
        dbg.setStroke(dp(a, 1), line);
        dl.setBackground(dbg);

        final TextView stat = new TextView(a);
        stat.setTextSize(12.5f);
        stat.setTextColor(sub);
        stat.setTypeface(Fonts.get(a, 0), Typeface.NORMAL);
        dl.addView(stat, new LinearLayout.LayoutParams(0, -2, 1f));

        final TextView act = chip(a, "نزّل", false, acc, sub, dark ? 0xFF1FA97A : 0xFF0B7A48, line);
        dl.addView(act, new LinearLayout.LayoutParams(dp(a, 76), dp(a, 34)));
        box.addView(dl);

        final int have = QuranAudio.surahDownloaded(a, surah);
        final int total = QuranAudio.surahCount(surah);
        stat.setText(have >= total ? "منزّلة بالكامل · " + QuranAudio.mb(QuranAudio.surahBytes(a, surah))
                : "منزّلة " + MushafData.ar(have) + " من " + MushafData.ar(total));

        if (have >= total) {
            act.setText("امسح");
            act.setTextColor(dark ? 0xFFE9C46A : 0xFFA9761D);
            act.setOnClickListener(v -> {
                QuranAudio.clearSurah(a, surah);
                d.dismiss();
                show(a, surah);
            });
        } else {
            act.setOnClickListener(v -> {
                act.setText("بينزّل…");
                act.setEnabled(false);
                QuranAudio.downloadSurah(a, surah, new QuranAudio.Cb() {
                    @Override public void progress(int done, int tot) {
                        stat.setText("بينزّل " + MushafData.ar(done) + " من " + MushafData.ar(tot));
                    }
                    @Override public void done(String error) {
                        if (error != null) {
                            stat.setText(error);
                            act.setText("جرّب تاني");
                            act.setEnabled(true);
                        } else {
                            stat.setText("خلص التنزيل · " + QuranAudio.mb(QuranAudio.surahBytes(a, surah)));
                            act.setText("امسح");
                            act.setEnabled(true);
                        }
                    }
                });
            });
        }

        // ---- المساحة
        LinearLayout sp = new LinearLayout(a);
        sp.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sp.setGravity(Gravity.CENTER_VERTICAL);
        sp.setPadding(0, dp(a, 14), 0, dp(a, 2));
        TextView spl = new TextView(a);
        spl.setText("المساحة المستخدمة: " + QuranAudio.mb(QuranAudio.totalBytes(a)) + " من " + QuranAudio.MAX_MB + " ميجا");
        spl.setTextSize(12);
        spl.setTextColor(sub);
        sp.addView(spl, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView clr = chip(a, "امسح الكل", false, sub, sub, card, line);
        sp.addView(clr, new LinearLayout.LayoutParams(dp(a, 84), dp(a, 32)));
        clr.setOnClickListener(v -> { QuranAudio.clearAll(a); d.dismiss(); show(a, surah); });
        box.addView(sp);

        TextView ok = new TextView(a);
        ok.setText("تمام");
        ok.setTextSize(14.5f);
        ok.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        ok.setGravity(Gravity.CENTER);
        ok.setTextColor(0xFFFFFFFF);
        GradientDrawable ob = new GradientDrawable();
        ob.setColor(0xFF0B7A48);
        ob.setCornerRadius(dp(a, 13));
        ok.setBackground(ob);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, dp(a, 44));
        olp.topMargin = dp(a, 12);
        box.addView(ok, olp);
        ok.setOnClickListener(v -> d.dismiss());

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
        }
        d.show();
        if (w != null) w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.96f),
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    static TextView label(Activity a, String s, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(color);
        t.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        t.setPadding(0, dp(a, 14), 0, dp(a, 6));
        return t;
    }

    static TextView chip(Activity a, String s, boolean on, int acc, int sub, int card, int line) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(12.5f);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Fonts.get(a, 0), on ? Typeface.BOLD : Typeface.NORMAL);
        t.setTextColor(on ? 0xFFFFFFFF : sub);
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? (acc == 0xFF8FE7C0 ? 0xFF1FA97A : acc) : card);
        g.setCornerRadius(dp(a, 11));
        if (!on) g.setStroke(dp(a, 1), line);
        t.setBackground(g);
        return t;
    }

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }
}
