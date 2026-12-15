package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/**
 * The adhkar tab: real sections, a counter on every dhikr, and the section that fits
 * the current prayer window comes first. Progress is kept for the day and starts over
 * quietly the next day. Text is the same verified حصن المسلم content already in the app.
 */
public class AdhkarPage {
    /** أقسام الأذكار: أسماء الأقسام وفهارس كل قسم في Adhkar.all(). */
    static final String[] SECTION_NAMES = {"الصباح والمساء", "تسبيح وصلوات", "النوم والاستيقاظ", "المسجد", "الخلاء", "الوضوء", "الطعام والشراب", "المنزل", "السفر", "الهم والكرب", "الاستغفار", "الرقية الشرعية"};
    static final int[][] SECTIONS = {
        {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 20, 22},
        {16, 17, 18, 19, 21, 23},
        {24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40},
        {41, 42, 43},
        {44, 45},
        {46, 47, 48, 49},
        {50, 51, 52, 53},
        {54, 55, 56},
        {57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68},
        {69, 70, 71, 72, 73, 74},
        {75, 76, 77, 78, 79, 80},
        {0, 1, 81, 82},
    };

    final MainActivity a;
    LinearLayout listBox;
    TextView summary;
    int section = 0;

    AdhkarPage(MainActivity a) { this.a = a; }

    static SharedPreferences p(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }

    static String dayKey() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    }

    static int progress(Context c, int index) {
        SharedPreferences sp = p(c);
        if (!dayKey().equals(sp.getString("adhDay", ""))) return 0;
        return sp.getInt("adh_" + index, 0);
    }

    static void setProgress(Context c, int index, int value) {
        SharedPreferences sp = p(c);
        SharedPreferences.Editor e = sp.edit();
        if (!dayKey().equals(sp.getString("adhDay", ""))) {
            // a new day: clear yesterday's counters
            for (int i = 0; i < 200; i++) e.remove("adh_" + i);
            e.putString("adhDay", dayKey());
        }
        e.putInt("adh_" + index, value);
        e.apply();
    }

    static void resetDay(Context c) {
        SharedPreferences.Editor e = p(c).edit();
        for (int i = 0; i < 200; i++) e.remove("adh_" + i);
        e.putString("adhDay", dayKey());
        e.apply();
    }

    /** Which part of the day it is, from the app's own offline prayer times. */
    static String windowLabel(Context c) {
        try {
            long now = System.currentTimeMillis();
            long[] t = PrayerManager.dayMillis(c, 0);
            if (t == null || t.length < 6) return "";
            if (now < t[0]) return "الليل — وقت هادي للذكر والصلاة على النبي";
            if (now < t[3]) return "الصباح — ده وقت أذكار الصباح";
            if (now < t[5]) return "بعد العصر — ده وقت أذكار المساء";
            return "الليل — وقت هادي للذكر والصلاة على النبي";
        } catch (Throwable e) {
            return "";
        }
    }

    static int windowSection(Context c) {
        try {
            long now = System.currentTimeMillis();
            long[] t = PrayerManager.dayMillis(c, 0);
            if (t == null || t.length < 6) return 0;
            return now < t[3] ? 0 : (now < t[5] ? 0 : 1);
        } catch (Throwable e) {
            return 0;
        }
    }

    View build() {
        LinearLayout root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);

        root.addView(a.text("الأذكار", 30, a.TXT, true));
        TextView sub = a.text("من حصن المسلم  •  كل ذكر بعدّاده، والعدد بيتحفظ لليوم", 13, a.SUB, false);
        sub.setPadding(0, a.dp(4), 0, a.dp(14));
        root.addView(sub);

        // ---- what fits this part of the day
        String win = windowLabel(a);
        if (!win.isEmpty()) {
            LinearLayout wc = a.card();
            wc.addView(a.text("الوقت الآن", 14, a.TXT, true));
            TextView wt = a.text(win, 13, a.SUB, false);
            wt.setPadding(0, a.dp(6), 0, a.dp(10));
            wt.setLineSpacing(0, 1.3f);
            wc.addView(wt);
            android.widget.Button wb = a.button("افتح القسم المناسب", true);
            wc.addView(wb, new LinearLayout.LayoutParams(-1, a.dp(44)));
            wb.setOnClickListener(v -> { section = windowSection(a); render(); });
            root.addView(wc);
        }

        // ---- reminders (existing)
        LinearLayout nc = a.card();
        nc.addView(a.text("تذكير بالإشعارات", 15, a.TXT, true));
        nc.addView(a.reminderRow("أذكار الصباح", true));
        nc.addView(a.reminderRow("أذكار المساء", false));
        TextView nn = a.text("الإشعار بيظهر قريب من الوقت وفيه ذكر قصير. اضغط عليه يفتح القائمة كاملة.", 12, a.SUB, false);
        nn.setPadding(0, a.dp(8), 0, 0);
        nc.addView(nn);
        root.addView(nc);

        a.buildRemember(root);

        // ---- sections
        root.addView(a.section("الأقسام"));
        LinearLayout secRow = new LinearLayout(a);
        root.addView(a.cardWrap(secRow));
        a.chipsScroll(secRow, SECTION_NAMES, section, i -> { section = i; render(); });

        summary = a.text("", 12, a.SUB, false);
        summary.setPadding(a.dp(4), a.dp(12), 0, 0);
        root.addView(summary);

        listBox = new LinearLayout(a);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        TextView reset = a.text("ابدأ عدّ اليوم من جديد", 13, a.SUB, true);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, a.dp(18), 0, 0);
        reset.setOnClickListener(v -> new android.app.AlertDialog.Builder(a)
            .setMessage("نصفّر عدّاد أذكار النهاردة؟")
            .setPositiveButton("أيوة", (d, w) -> { resetDay(a); render(); })
            .setNegativeButton("لأ", null).show());
        root.addView(reset);

        render();
        return sv;
    }

    void render() {
        if (listBox == null) return;
        listBox.removeAllViews();
        List<Adhkar.D> all = Adhkar.all(a);
        int[] idx = SECTIONS[Math.min(Math.max(0, section), SECTIONS.length - 1)];
        int done = 0, total = 0;
        for (int i : idx) {
            if (i >= all.size()) continue;
            Adhkar.D d = all.get(i);
            int target = Math.max(1, d.n);
            int have = Math.min(target, progress(a, i));
            if (have >= target) done++;
            total++;
            listBox.addView(item(i, d, have, target));
        }
        if (summary != null) summary.setText("خلّصت " + MushafData.ar(done) + " من " + MushafData.ar(total));
    }

    View item(final int index, Adhkar.D d, int have, int target) {
        final boolean finished = have >= target;
        LinearLayout c = a.card();
        if (finished) c.setBackground(a.round(a.dark ? 0xFF123024 : 0xFFE4F4EC, 26, 1, a.ACC));

        TextView t = a.text(d.t, 17, a.TXT, false);
        t.setLineSpacing(0, 1.45f);
        c.addView(t);

        if (d.s != null && !d.s.isEmpty()) {
            TextView src = a.text(d.s, 11, a.SUB, false);
            src.setPadding(0, a.dp(6), 0, 0);
            c.addView(src);
        }

        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, a.dp(10), 0, 0);

        final TextView cnt = a.text(finished ? "تمّ ✓" : MushafData.ar(have) + " / " + MushafData.ar(target), 13, finished ? a.ACC : a.SUB, true);
        row.addView(cnt, new LinearLayout.LayoutParams(0, -2, 1f));

        if (!finished) {
            TextView plus = a.text("عدّ  +", 13, Color.WHITE, true);
            plus.setGravity(Gravity.CENTER);
            plus.setPadding(a.dp(16), a.dp(7), a.dp(16), a.dp(7));
            plus.setBackground(a.round(a.ACC, 18, 0, 0));
            row.addView(plus);
        }
        c.addView(row);

        View.OnClickListener tap = v -> {
            int now = progress(a, index);
            if (now >= target) return;
            int next = now + 1;
            setProgress(a, index, next);
            buzz(next >= target ? 60 : 10);
            render();
        };
        c.setOnClickListener(tap);
        for (int k = 0; k < row.getChildCount(); k++) row.getChildAt(k).setOnClickListener(tap);
        return c;
    }

    void buzz(int ms) {
        try {
            Vibrator v = (Vibrator) a.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(ms);
        } catch (Throwable ignored) { }
    }
}
