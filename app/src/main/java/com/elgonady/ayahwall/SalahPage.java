package com.elgonady.ayahwall;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import java.util.List;
import java.util.Map;

/** "صلواتي": log the five prayers, keep the streak, work through qada, and see the month. */
public class SalahPage {
    static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    final MainActivity a;
    LinearLayout root;
    int today;

    SalahPage(MainActivity a) { this.a = a; }

    View build() {
        root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);
        fill();
        return sv;
    }

    void rebuild() { if (root != null) fill(); }

    void fill() {
        root.removeAllViews();
        if (!SalahLog.on(a)) { intro(); return; }
        today = SalahStats.today();
        SalahLog.prune(a, today);
        Map<Integer, int[]> log = SalahLog.all(a);
        int[] day = SalahLog.day(a, today);
        int streak = SalahStats.streak(log, today);
        int best = SalahStats.best(log, today);
        int done = SalahStats.prayed(day);
        List<int[]> owed = SalahStats.qada(log);

        root.addView(a.text("صلواتي", 24, a.TXT, true));
        TextView sub = a.text("بتسجّل لنفسك بس، وكل حاجة محفوظة على موبايلك من غير إنترنت.", 13, a.SUB, false);
        sub.setLineSpacing(0, 1.3f); sub.setPadding(0, a.dp(4), 0, a.dp(14)); root.addView(sub);

        // hero: the streak and today's progress
        LinearLayout hero = new LinearLayout(a); hero.setOrientation(LinearLayout.VERTICAL); hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(a.dp(20), a.dp(22), a.dp(20), a.dp(22));
        hero.setBackground(a.round(a.ACC, 30, 0, 0));
        hero.addView(centered(a.text("السلسلة", 13, 0xCCFFFFFF, false)));
        TextView big = a.text(MushafData.ar(streak), 46, 0xFFFFFFFF, true);
        big.setPadding(0, a.dp(2), 0, 0); hero.addView(centered(big));
        hero.addView(centered(a.text("يوم على التوالي", 14, 0xCCFFFFFF, false)));

        LinearLayout segs = new LinearLayout(a); segs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        segs.setPadding(0, a.dp(16), 0, 0);
        for (int i = 0; i < 5; i++) {
            View v = new View(a);
            v.setBackground(a.round(i < done ? 0xFFE8D9A8 : 0x33FFFFFF, 6, 0, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(8), 1f);
            lp.setMarginEnd(a.dp(i == 4 ? 0 : 6));
            segs.addView(v, lp);
        }
        hero.addView(segs);
        TextView prog = a.text(done == 5 ? "النهاردة كامل، ربنا يتقبّل" : "النهاردة " + MushafData.ar(done) + " من ٥", 13, 0xFFFFFFFF, true);
        prog.setPadding(0, a.dp(10), 0, 0); hero.addView(centered(prog));
        if (best > streak) {
            TextView b = a.text("أطول سلسلة: " + daysText(best), 12, 0x99FFFFFF, false);
            b.setPadding(0, a.dp(6), 0, 0); hero.addView(centered(b));
        }
        root.addView(hero);

        // حديقة الحسنات: نبتة واحدة بتكبر مع الأيام الكاملة، من غير أي لوم
        LinearLayout gc = a.card();
        gc.setGravity(Gravity.CENTER_HORIZONTAL);
        gc.addView(a.text("حديقة الحسنات", 12, a.SUB, false));
        GardenView garden = new GardenView(a, a.ACC, 0xFFE8D9A8, a.dark ? 0xFF2A3D2A : 0xFFD0DCB8, a.dark ? 0xFF6B5B3A : 0xFFB9A98A, streak);
        gc.addView(garden, new LinearLayout.LayoutParams(a.dp(180), a.dp(150)));
        gc.addView(a.text(streak == 0 ? "أول يوم كامل بيطلّع النبتة" : (streak < 10 ? "نبتتك بتكبر مع كل يوم كامل" : "شجرتك كاملة، ربنا يتقبّل"), 12, a.SUB, false));
        LinearLayout.LayoutParams gcl = new LinearLayout.LayoutParams(-1, -2); gcl.topMargin = a.dp(14);
        root.addView(gc, gcl);

        // today
        root.addView(a.section("النهاردة"));
        LinearLayout tc = a.card();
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
            tc.addView(row);
        }
        root.addView(tc);

        // qada: a list to work through, never a scolding
        if (!owed.isEmpty()) {
            root.addView(a.section("قضاء"));
            LinearLayout qc = a.card();
            TextView qh = a.text("عليك " + owedText(owed.size()) + " تقضيها", 15, a.TXT, true);
            qc.addView(qh);
            TextView qn = a.text("اقضيها في أي وقت يناسبك. القضاء بيفكّ الدين ويرجّع اليوم في السجل، ومش بيأثر على السلسلة.", 12, a.SUB, false);
            qn.setLineSpacing(0, 1.25f); qn.setPadding(0, a.dp(4), 0, a.dp(6)); qc.addView(qn);
            int shown = 0;
            for (final int[] q : owed) {
                if (shown++ >= 12) break;
                LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, a.dp(8), 0, a.dp(4));
                row.addView(a.text(SalahStats.PRAYERS[q[1]] + " · " + dayLabel(q[0]), 14, a.TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
                TextView b = a.text("قضيتها", 13, 0xFFFFFFFF, true);
                b.setGravity(Gravity.CENTER);
                b.setBackground(a.round(a.ACC, 20, 0, 0));
                row.addView(b, new LinearLayout.LayoutParams(a.dp(84), a.dp(40)));
                b.setOnClickListener(v -> { SalahLog.set(a, q[0], q[1], SalahStats.QADA); rebuild(); });
                qc.addView(row);
            }
            if (owed.size() > shown) {
                TextView rest = a.text("و" + MushafData.ar(owed.size() - shown) + " كمان تحت، هتلاقيها هنا بعد ما تخلّص دول.", 12, a.SUB, false);
                rest.setPadding(0, a.dp(8), 0, 0); qc.addView(rest);
            }
            root.addView(qc);
        }

        // the last two weeks
        root.addView(a.section("آخر أسبوعين"));
        LinearLayout wc = a.card();
        LinearLayout cells = new LinearLayout(a); cells.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 13; i >= 0; i--) {
            int d = SalahStats.shift(today, -i);
            int[] dd = log.get(d);
            int bg, fg;
            if (SalahStats.complete(dd)) { bg = a.ACC; fg = 0xFFFFFFFF; }
            else if (SalahStats.prayed(dd) > 0) { bg = a.dark ? 0xFF3E5A2C : 0xFFD6E5BC; fg = a.TXT; }
            else { bg = a.dark ? 0xFF22301F : 0xFFEFF3E4; fg = a.SUB; }
            TextView cell = a.text(MushafData.ar(SalahStats.dayOfMonth(d)), 10, fg, SalahStats.complete(dd));
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(a.round(bg, 9, 0, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(38), 1f);
            lp.setMarginEnd(a.dp(i == 0 ? 0 : 4));
            cells.addView(cell, lp);
        }
        wc.addView(cells);
        TextView legend = a.text("كل مربع يوم: الغامق يوم كامل، والفاتح فيه صلوات مسجّلة، والفاضي لسه.", 12, a.SUB, false);
        legend.setLineSpacing(0, 1.25f); legend.setPadding(0, a.dp(12), 0, 0); wc.addView(legend);
        root.addView(wc);

        // this month, prayer by prayer
        int y = SalahStats.year(today), m = SalahStats.month(today);
        int[][] mc = SalahStats.monthCounts(log, y, m);
        int completeDays = SalahStats.monthComplete(log, y, m);
        root.addView(a.section("الشهر ده"));
        LinearLayout sc = a.card();
        sc.addView(a.text("أيام كاملة: " + MushafData.ar(completeDays), 15, a.TXT, true));
        for (int k = 0; k < 5; k++) {
            LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, a.dp(8), 0, 0);
            row.addView(a.text(SalahStats.PRAYERS[k], 14, a.TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
            String s = MushafData.ar(mc[0][k]) + " في وقتها";
            if (mc[1][k] > 0) s += " · " + MushafData.ar(mc[1][k]) + " متأخرة";
            if (mc[3][k] > 0) s += " · " + MushafData.ar(mc[3][k]) + " قضاء";
            if (mc[2][k] > 0) s += " · " + MushafData.ar(mc[2][k]) + " لسه";
            row.addView(a.text(s, 12, a.SUB, false));
            sc.addView(row);
        }
        TextView note = a.text("لو غلطت في تسجيل صلاة، اضغط على نفس الحالة تاني وهتتشال.", 12, a.SUB, false);
        note.setLineSpacing(0, 1.25f); note.setPadding(0, a.dp(14), 0, 0); sc.addView(note);
        root.addView(sc);

        // اختيارية: بتتقفل من هنا في أي وقت، والإيقاف لوحده مش بيمسح حاجة
        root.addView(a.section("الإعداد"));
        LinearLayout offc = a.card();
        Switch off = new Switch(a); off.setText("متابعة الصلوات شغّالة"); off.setTextColor(a.TXT); off.setTextSize(15);
        off.setTypeface(Fonts.get(a, 0)); off.setChecked(true);
        offc.addView(off);
        TextView offn = a.text("لو قفلتها، التبويب بيختفي من القايمة، وسجل الصلوات بيفضل محفوظ على موبايلك زي ما هو. المسح حاجة تانية خالص، وبتعملها بنفسك من الزرار اللي تحت.", 12, a.SUB, false);
        offn.setLineSpacing(0, 1.25f); offn.setPadding(0, a.dp(6), 0, a.dp(12)); offc.addView(offn);
        Button wipe = a.button("امسح سجلي", false);
        offc.addView(wipe, new LinearLayout.LayoutParams(-1, a.dp(46)));
        TextView priv = a.text("سجلك بيتحفظ على الموبايل بس، ومش بيتنقل للنسخ الاحتياطي السحابي، ومفيش أي حاجة بتتبعت عنه.", 12, a.SUB, false);
        priv.setLineSpacing(0, 1.25f); priv.setPadding(0, a.dp(10), 0, 0); offc.addView(priv);
        root.addView(offc);
        off.setOnCheckedChangeListener((b, on) -> {
            if (!on) { SalahLog.setOn(a, false); SalahReminder.schedule(a); a.fillDrawer(); rebuild(); }
        });
        wipe.setOnClickListener(v -> new AlertDialog.Builder(a)
            .setTitle("امسح سجلي؟")
            .setMessage("هيتشال كل سجل الصلوات والسلسلة والقضاء من الموبايل، ومش هينفع نرجّعه. متابعة الصلوات نفسها هتفضل مفعّلة.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("امسح", (d, w) -> { SalahLog.clear(a); rebuild(); })
            .show());
    }

    /** What the feature does before it is turned on: one card, one button, nothing running. */
    void intro() {
        root.addView(a.text("صلواتي", 24, a.TXT, true));
        TextView sub = a.text("متابعة اختيارية: تسجيل الخمس صلوات والسلسلة والقضاء.", 13, a.SUB, false);
        sub.setLineSpacing(0, 1.3f); sub.setPadding(0, a.dp(4), 0, a.dp(14)); root.addView(sub);
        LinearLayout c = a.card();
        c.addView(a.text("إيه اللي هيتفعّل؟", 15, a.TXT, true));
        TextView d = a.text("تسجيل كل صلاة (في وقتها، متأخرة، فاتت)، سلسلة الأيام، وقايمة قضاء. كل حاجة على موبايلك بس، من غير إنترنت ولا حسابات، ومفيش إشعارات ولا صلاحيات جديدة.", 12, a.SUB, false);
        d.setLineSpacing(0, 1.3f); d.setPadding(0, a.dp(6), 0, a.dp(12)); c.addView(d);
        Button b = a.button("فعّل متابعة الصلوات", true);
        c.addView(b, new LinearLayout.LayoutParams(-1, a.dp(48)));
        b.setOnClickListener(v -> {
            SalahLog.setOn(a, true);
            a.askNotif();
            SalahReminder.schedule(a);
            a.fillDrawer();
            rebuild();
        });
        TextView n = a.text("تقدر تقفلها في أي وقت وبياناتك بتفضل محفوظة، أو تمسحها بنفسك من جوه «صلواتي».", 12, a.SUB, false);
        n.setLineSpacing(0, 1.25f); n.setPadding(0, a.dp(10), 0, 0); c.addView(n);
        TextView pv = a.text("سجلك على الموبايل بس، ومش بيتنقل للنسخ الاحتياطي السحابي.", 12, a.SUB, false);
        pv.setLineSpacing(0, 1.25f); pv.setPadding(0, a.dp(6), 0, 0); c.addView(pv);
        root.addView(c);
    }

    View centered(TextView t) {
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        t.setLayoutParams(lp);
        return t;
    }

    /** "صلاة واحدة", "صلاتين", "٥ صلوات": a count that reads right, without blame. */
    static String owedText(int n) {
        if (n <= 0) return "مفيش قضاء";
        if (n == 1) return "صلاة واحدة";
        if (n == 2) return "صلاتين";
        return MushafData.ar(n) + " " + (n <= 10 ? "صلوات" : "صلاة");
    }

    /** "يوم واحد", "يومين", "٥ أيام". */
    static String daysText(int n) {
        if (n == 1) return "يوم واحد";
        if (n == 2) return "يومين";
        return MushafData.ar(n) + " " + (n <= 10 ? "أيام" : "يوم");
    }

    String dayLabel(int ymd) {
        int d = SalahStats.shift(today, 0);
        if (ymd == d) return "النهاردة";
        if (ymd == SalahStats.shift(d, -1)) return "امبارح";
        return MushafData.ar(SalahStats.dayOfMonth(ymd)) + " " + MONTHS[Math.max(0, Math.min(11, SalahStats.month(ymd) - 1))];
    }
}
