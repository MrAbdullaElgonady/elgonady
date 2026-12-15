package com.elgonady.ayahwall;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

public class PrayerPage {
    final MainActivity a;
    LinearLayout root; QiblaView qibla; MediaPlayer mp;
    TextView locView, exactView, heroLabel, heroName, heroCount, heroTime;

    PrayerPage(MainActivity a) { this.a = a; }

    View build() {
        root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);
        fill();
        return sv;
    }

    void rebuild() { if (qibla != null) qibla.stop(); fill(); }
    void stop() { if (qibla != null) qibla.stop(); if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; } }

    void fill() {
        root.removeAllViews();
        root.addView(a.text("مواقيت الصلاة", 24, a.TXT, true));
        TextView sub = a.text("بتتحسب على الموبايل من غير إنترنت", 13, a.SUB, false); sub.setPadding(0, a.dp(4), 0, a.dp(14)); root.addView(sub);

        // hero: next prayer + countdown
        long[] t = PrayerManager.dayMillis(a, 0);
        PrayerManager.Next nx = PrayerManager.next(a, false);
        LinearLayout hero = new LinearLayout(a); hero.setOrientation(LinearLayout.VERTICAL); hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(a.dp(20), a.dp(26), a.dp(20), a.dp(26));
        hero.setBackground(a.round(a.dark ? 0xFF0B7A48 : a.ACC, 30, 0, 0));
        heroLabel = a.text("الصلاة الجاية", 13, 0xCCFFFFFF, false);
        heroName = a.text(nx != null ? PPrefs.PRAYERS[nx.prayer] : "-", 34, 0xFFFFFFFF, true);
        heroCount = a.text("", 30, 0xFFE9C46A, true); heroCount.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        heroTime = a.text(nx != null ? PrayerManager.fmt(nx.at) : "", 14, 0xCCFFFFFF, false);
        hero.addView(heroLabel); hero.addView(heroName); hero.addView(heroCount); hero.addView(heroTime);
        root.addView(hero);

        LinearLayout tc = a.card();
        tc.addView(a.text(PPrefs.locationName(a) + "  •  " + PrayerCalc.METHODS[PPrefs.method(a)], 12, a.SUB, false));
        long now = System.currentTimeMillis();
        for (int i = 0; i < 6; i++) {
            boolean isNext = nx != null && i != 1 && PPrefs.PRAYER_IDX[nx.prayer] == i && nx.at == t[i];
            boolean past = t[i] > 0 && t[i] < now;
            int col = isNext ? 0xFFFFFFFF : (past ? a.SUB : a.TXT);
            LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12));
            if (isNext) row.setBackground(a.round(a.dark ? 0xFF0B7A48 : a.ACC, 16, 0, 0));
            row.addView(a.text(PrayerCalc.NAMES[i], 17, col, isNext), new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(a.text(t[i] > 0 ? PrayerManager.fmt(t[i]) : "-", 17, col, isNext));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2); rl.topMargin = a.dp(6);
            tc.addView(row, rl);
        }
        LinearLayout.LayoutParams tcl = new LinearLayout.LayoutParams(-1, -2); tcl.topMargin = a.dp(14);
        root.addView(tc, tcl);

        // تسجيل الصلوات: في نفس الشاشة اللي فيها المواقيت، وبس لما المستخدم يفعّل المتابعة
        if (SalahLog.on(a)) {
            root.addView(a.section("صلوات النهاردة"));
            root.addView(logCard());
            root.addView(a.section("وضع الصلاة"));
            root.addView(focusCard(nx));
        }

        // أذكار بعد الصلاة وبين الأذان والإقامة، مربوطة بشاشة الصلاة نفسها
        SalahAdhkar.addTo(a, root);

        // alerts
        root.addView(a.section("التنبيهات"));
        LinearLayout ac = a.card();
        Switch master = sw("تنبيه بوقت الصلاة", PPrefs.on(a));
        master.setOnCheckedChangeListener((b, on) -> {
            PPrefs.setOn(a, on);
            if (on) { a.askNotif(); askExact(); }
            PrayerManager.channels(a); PrayerManager.schedule(a); a.updateBanner();
        });
        ac.addView(master);
        for (int k = 0; k < 5; k++) {
            final int kk = k;
            Switch s = sw(PPrefs.PRAYERS[k], PPrefs.prayerOn(a, k));
            s.setPadding(a.dp(14), a.dp(6), 0, 0);
            s.setOnCheckedChangeListener((b, on) -> { PPrefs.setPrayerOn(a, kk, on); PrayerManager.schedule(a); });
            ac.addView(s);
        }
        exactView = a.text("", 12, a.SUB, false); exactView.setPadding(0, a.dp(10), 0, 0); ac.addView(exactView);
        updateExact();
        exactView.setOnClickListener(v -> askExact());
        Button keep = a.button("خلّي التنبيه شغّال بعد سحب التطبيق", false);
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-1, a.dp(46)); kl.topMargin = a.dp(10);
        ac.addView(keep, kl);
        keep.setOnClickListener(v -> a.showTab(0));
        root.addView(ac);

        root.addView(a.section("الأصوات"));
        LinearLayout sc = a.card();
        soundRow(sc, "صوت الفجر", true);
        soundRow(sc, "باقي الصلوات", false);
        Button pick = a.button("أضف ملف صوت من عندي", false);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, a.dp(48)); pl.topMargin = a.dp(14);
        sc.addView(pick, pl);
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("audio/*");
            try { a.startActivityForResult(Intent.createChooser(i, "اختار ملف الأذان"), 12); }
            catch (Exception e) { Toast.makeText(a, "مفيش تطبيق ملفات متاح", Toast.LENGTH_SHORT).show(); }
        });
        TextView sn = a.text("٧ أصوات أذان وتنبيه هادي. لو غيّرت الصوت، الجديد بيشتغل من التنبيه الجاي.", 12, a.SUB, false);
        sn.setLineSpacing(0, 1.25f); sn.setPadding(0, a.dp(10), 0, 0); sc.addView(sn);

        final TextView ts = a.text("جرّبه بنفسك: بيتظبط كتنبيه حقيقي بعد دقيقة، اقفل التطبيق واسحبه من قائمة التطبيقات المفتوحة واستنى.", 12, a.SUB, false);
        ts.setLineSpacing(0, 1.25f); ts.setPadding(0, a.dp(6), 0, a.dp(8)); sc.addView(ts);
        Button test = a.button("اختبر الأذان بعد دقيقة", false);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, a.dp(48)); tl.topMargin = a.dp(2);
        sc.addView(test, tl);
        test.setOnClickListener(v -> {
            PrayerManager.testIn(a, 60);
            ts.setText("اتظبط على " + PrayerManager.fmt(System.currentTimeMillis() + 60_000) + ". اقفل التطبيق واسحبه من المفتوحة دلوقتي، هيشتغل لوحده.");
            Toast.makeText(a, "التجربة بعد دقيقة", Toast.LENGTH_SHORT).show();
        });
        root.addView(sc);

        // location
        root.addView(a.section("الموقع"));
        LinearLayout lc = a.card();
        locView = a.text(PPrefs.locationName(a), 15, a.TXT, true); lc.addView(locView);
        LinearLayout lr = new LinearLayout(a); lr.setPadding(0, a.dp(10), 0, 0);
        Button gps = a.button("استخدم موقعي", PPrefs.city(a) < 0);
        Button man = a.button("اختار مدينة", PPrefs.city(a) >= 0);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, a.dp(46), 1f); l1.setMarginEnd(a.dp(8));
        lr.addView(gps, l1); lr.addView(man, new LinearLayout.LayoutParams(0, a.dp(46), 1f));
        lc.addView(lr);
        TextView ln = a.text("التطبيق بيحدّث موقعك لما تفتحه، والمواقيت بتتحسب على موبايلك.", 12, a.SUB, false);
        ln.setPadding(0, a.dp(8), 0, 0); lc.addView(ln);
        root.addView(lc);
        gps.setOnClickListener(v -> { PPrefs.setCity(a, -1); requestFix(); });
        man.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("اختار المدينة").setItems(Cities.NAMES, (d, i) -> {
            PPrefs.setCity(a, i); changed();
        }).show());

        // method
        root.addView(a.section("طريقة الحساب"));
        LinearLayout mc = a.card();
        Button mb = a.button(PrayerCalc.METHODS[PPrefs.method(a)], false);
        mc.addView(mb, new LinearLayout.LayoutParams(-1, a.dp(46)));
        mb.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("طريقة الحساب").setItems(PrayerCalc.METHODS, (d, i) -> { PPrefs.setMethod(a, i); changed(); }).show());
        LinearLayout ar = new LinearLayout(a); ar.setPadding(0, a.dp(10), 0, 0); mc.addView(ar);
        a.chips(ar, PPrefs.ASR, PPrefs.asr(a), i -> { PPrefs.setAsr(a, i); changed(); });
        TextView mn = a.text("الافتراضي: الهيئة المصرية العامة للمساحة.", 12, a.SUB, false);
        mn.setPadding(0, a.dp(8), 0, 0); mc.addView(mn);
        root.addView(mc);

        root.addView(a.section("تعديل بالدقايق"));
        LinearLayout jc = a.card();
        for (int i = 0; i < 6; i++) {
            final int ii = i;
            LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, a.dp(4), 0, a.dp(4));
            row.addView(a.text(PrayerCalc.NAMES[i], 15, a.TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
            final TextView val = a.text(adjLabel(PPrefs.adj(a, i)), 15, a.TXT, true); val.setGravity(Gravity.CENTER);
            Button minus = a.button("−", false), plus = a.button("+", false);
            row.addView(minus, new LinearLayout.LayoutParams(a.dp(52), a.dp(44)));
            row.addView(val, new LinearLayout.LayoutParams(a.dp(64), -2));
            row.addView(plus, new LinearLayout.LayoutParams(a.dp(52), a.dp(44)));
            minus.setOnClickListener(v -> { PPrefs.setAdj(a, ii, Math.max(-30, PPrefs.adj(a, ii) - 1)); val.setText(adjLabel(PPrefs.adj(a, ii))); PrayerManager.schedule(a); a.updateBanner(); });
            plus.setOnClickListener(v -> { PPrefs.setAdj(a, ii, Math.min(30, PPrefs.adj(a, ii) + 1)); val.setText(adjLabel(PPrefs.adj(a, ii))); PrayerManager.schedule(a); a.updateBanner(); });
            jc.addView(row);
        }
        root.addView(jc);

        // qibla
        root.addView(a.section("القبلة"));
        LinearLayout qc = a.card(); qc.setGravity(Gravity.CENTER_HORIZONTAL);
        double[] ll = PPrefs.location(a);
        qc.addView(a.text("اتجاه القبلة: " + Math.round(PrayerCalc.qibla(ll[0], ll[1])) + "° من الشمال", 15, a.TXT, true));
        qibla = new QiblaView(a, a.TXT, a.ACC);
        boolean ok = qibla.start();
        if (ok) {
            qc.addView(qibla, new LinearLayout.LayoutParams(a.dp(240), a.dp(240)));
            TextView qs = a.text("ثبّت الموبايل أفقي لحظة...", 15, a.TXT, true);
            qs.setGravity(Gravity.CENTER); qs.setPadding(0, a.dp(8), 0, a.dp(4));
            qc.addView(qs);
            qibla.setStatus(qs);
            qc.addView(a.text("لف الموبايل لحد ما السهم يبقى أخضر. امسك الموبايل أفقي وابعد عن المعادن والمغناطيس.", 12, a.SUB, false));
            Switch bz = sw("اهتزاز لما تبقى على القبلة", QiblaView.buzzOn(a));
            bz.setOnCheckedChangeListener((v, on) -> QiblaView.setBuzz(a, on));
            qc.addView(bz);
        } else {
            qc.addView(a.text("الموبايل مفيهوش حساس بوصلة. اتجاه القبلة بالدرجات فوق من الشمال الحقيقي.", 12, a.SUB, false));
        }
        root.addView(qc);
    }

    /** وضع الصلاة: شاشة هادية، وزرار الإيقاف دايمًا ظاهر جواها. */
    LinearLayout focusCard(PrayerManager.Next nx) {
        LinearLayout c = a.card();
        c.addView(a.text("اقفل الدنيا شوية وابقى مع الصلاة", 16, a.TXT, true));
        TextView d = a.text("بتفتح شاشة هادية والشاشة مش بتنطفي لحد ما تسجّل الصلاة أو توقفها بنفسك. مفيش قفل لتطبيقات تانية — التطبيق مش بيطلب صلاحية إتاحة.", 13, a.SUB, false);
        d.setLineSpacing(0, 1.3f); d.setPadding(0, a.dp(6), 0, a.dp(12)); c.addView(d);
        Button b = a.button(nx != null ? "ابدأ وضع الصلاة (" + PPrefs.PRAYERS[nx.prayer] + ")" : "ابدأ وضع الصلاة", true);
        b.setOnClickListener(v -> PrayerFocus.open(a, nx != null ? nx.prayer : 0));
        c.addView(b, new LinearLayout.LayoutParams(-1, a.dp(48)));
        return c;
    }

    LinearLayout logCard() {
        final int today = SalahStats.today();
        final int[] day = SalahLog.day(a, today);
        LinearLayout c = a.card();
        long[] t = PrayerManager.dayMillis(a, 0);
        for (int k = 0; k < 5; k++) {
            final int kk = k;
            LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, a.dp(6), 0, a.dp(6));
            LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(a.text(SalahStats.PRAYERS[k], 16, a.TXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
            long at = t[PPrefs.PRAYER_IDX[k]];
            head.addView(a.text(at > 0 ? PrayerManager.fmt(at) : "-", 14, a.SUB, false));
            row.addView(head);
            LinearLayout chips = new LinearLayout(a); chips.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            chips.setPadding(0, a.dp(8), 0, 0);
            a.chips(chips, SalahStats.LABELS, day[k] - 1, i -> { SalahLog.set(a, today, kk, i + 1); rebuild(); });
            row.addView(chips);
            c.addView(row);
        }
        java.util.Map<Integer, int[]> log = SalahLog.all(a);
        int streak = SalahStats.streak(log, today);
        TextView s = a.text(streak > 0 ? "سلسلتك: " + MushafData.ar(streak) + " يوم على التوالي" : "أول يوم كامل يفتح السلسلة", 13, a.SUB, false);
        s.setPadding(0, a.dp(10), 0, 0); c.addView(s);
        int owed = SalahStats.qadaCount(log);
        if (owed > 0) {
            TextView q = a.text("وعليك " + SalahPage.owedText(owed) + " قضاء، اقضيها وقت ما تحب", 13, a.SUB, false);
            q.setPadding(0, a.dp(4), 0, 0); c.addView(q);
        }
        Button more = a.button("كل الأيام والإحصائيات", false);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, a.dp(46)); ml.topMargin = a.dp(10);
        c.addView(more, ml);
        more.setOnClickListener(v -> a.showTab(10));
        return c;
    }

    String adjLabel(int v) { return (v > 0 ? "+" : "") + v + " د"; }

    Switch sw(String label, boolean on) {
        Switch s = new Switch(a); s.setText(label); s.setTextColor(a.TXT); s.setTextSize(15); s.setTypeface(Fonts.get(a, 0)); s.setChecked(on);
        return s;
    }

    void soundRow(LinearLayout parent, String label, boolean fajr) {
        LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, a.dp(8), 0, a.dp(4));
        LinearLayout mid = new LinearLayout(a); mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(a.text(label, 12, a.SUB, false));
        int cur = fajr ? PPrefs.fajrSound(a) : PPrefs.otherSound(a);
        TextView name = a.text(PPrefs.SOUNDS[cur], 15, a.TXT, true); name.setPadding(0, a.dp(2), 0, 0); mid.addView(name);
        row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
        Button ch = a.button("تغيير", false); Button pl = a.button("▶", false);
        row.addView(ch, new LinearLayout.LayoutParams(a.dp(76), a.dp(44)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(a.dp(52), a.dp(44)); plp.setMarginStart(a.dp(8));
        row.addView(pl, plp);
        parent.addView(row);
        ch.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle(label).setSingleChoiceItems(PPrefs.SOUNDS, fajr ? PPrefs.fajrSound(a) : PPrefs.otherSound(a), (d, i) -> {
            if (i == PPrefs.CUSTOM && !PPrefs.customFile(a).exists()) { Toast.makeText(a, "أضف ملف صوت الأول", Toast.LENGTH_SHORT).show(); return; }
            if (fajr) PPrefs.setFajrSound(a, i); else PPrefs.setOtherSound(a, i);
            d.dismiss(); rebuild();
        }).show());
        pl.setOnClickListener(v -> preview(fajr ? PPrefs.fajrSound(a) : PPrefs.otherSound(a)));
    }

    void preview(int s) {
        try {
            if (mp != null) { mp.release(); mp = null; }
            if (s != PPrefs.CUSTOM && PPrefs.SOUND_KEYS[s].isEmpty()) { Toast.makeText(a, "ده صوت إشعار الموبايل الافتراضي", Toast.LENGTH_SHORT).show(); return; }
            if (s == PPrefs.CUSTOM) {
                mp = new MediaPlayer(); mp.setDataSource(PPrefs.customFile(a).getAbsolutePath()); mp.prepare();
            } else {
                int id = a.getResources().getIdentifier(PPrefs.SOUND_KEYS[s], "raw", a.getPackageName());
                mp = MediaPlayer.create(a, id);
            }
            mp.setOnCompletionListener(m -> { m.release(); mp = null; });
            mp.start();
            Toast.makeText(a, "بيشتغل... اضغط ▶ تاني لإعادة التشغيل", Toast.LENGTH_SHORT).show();
        } catch (Exception e) { Toast.makeText(a, "تعذّر تشغيل الصوت", Toast.LENGTH_SHORT).show(); }
    }

    void tick(PrayerManager.Next n, long secs, String left) {
        if (heroCount != null) { heroCount.setText(left); heroName.setText(PPrefs.PRAYERS[n.prayer]); heroTime.setText(PrayerManager.fmt(n.at)); }
    }

    void changed() { PrayerManager.schedule(a); a.updateBanner(); rebuild(); }

    void updateExact() {
        if (exactView == null) return;
        boolean ok = PrayerManager.canExact(a);
        exactView.setText(ok ? "✓ التنبيهات بتيجي في وقتها بالظبط" : "⚠ اضغط هنا واسمح بالتنبيهات في وقتها عشان الأذان يجي بالظبط");
        exactView.setTextColor(ok ? 0xFF2F8F5B : 0xFFC77A1E);
    }

    void askExact() {
        if (Build.VERSION.SDK_INT >= 31 && !PrayerManager.canExact(a)) {
            try { a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + a.getPackageName()))); } catch (Exception ignored) { }
        }
    }

    void onResume() { updateExact(); PrayerManager.schedule(a); if (qibla != null) qibla.start(); }

    // ---- GPS
    void requestFix() {
        if (a.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
            && a.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 7);
            return;
        }
        fix();
    }

    @SuppressWarnings("deprecation")
    void fix() {
        try {
            final LocationManager lm = (LocationManager) a.getSystemService(android.content.Context.LOCATION_SERVICE);
            Location best = null;
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null) { PPrefs.setGps(a, best.getLatitude(), best.getLongitude()); changed(); }
            else Toast.makeText(a, "بدوّر على موقعك...", Toast.LENGTH_SHORT).show();
            for (String p : lm.getProviders(true)) {
                if (p.equals(LocationManager.PASSIVE_PROVIDER)) continue;
                lm.requestSingleUpdate(p, new LocationListener() {
                    @Override public void onLocationChanged(Location l) { PPrefs.setGps(a, l.getLatitude(), l.getLongitude()); a.runOnUiThread(() -> changed()); }
                    @Override public void onStatusChanged(String s, int i, Bundle b) { }
                    @Override public void onProviderEnabled(String s) { }
                    @Override public void onProviderDisabled(String s) { }
                }, a.getMainLooper());
            }
            if (best == null && lm.getProviders(true).isEmpty()) {
                Toast.makeText(a, "فعّل الموقع من إعدادات الموبايل أو اختار مدينة", Toast.LENGTH_LONG).show();
                PPrefs.setCity(a, 0); rebuild();
            }
        } catch (Exception e) { Toast.makeText(a, "تعذّر تحديد الموقع، اختار مدينة", Toast.LENGTH_LONG).show(); }
    }
}
