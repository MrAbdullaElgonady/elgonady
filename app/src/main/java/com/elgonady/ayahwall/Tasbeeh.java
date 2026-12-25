package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** "المسبحة": a plain counter. Tap to count, the number survives closing the app. */
public class Tasbeeh {
    static final String[] PHRASES = {
        "سُبْحَانَ اللَّهِ",
        "الْحَمْدُ لِلَّهِ",
        "اللَّهُ أَكْبَرُ",
        "لَا إِلَهَ إِلَّا اللَّهُ",
        "أَسْتَغْفِرُ اللَّهَ",
        "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ",
        "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ"
    };
    static final String[] PHRASE_LABELS = {
        "سبحان الله",
        "الحمد لله",
        "الله أكبر",
        "لا إله إلا الله",
        "أستغفر الله",
        "الصلاة على النبي",
        "لا حول ولا قوة",
        "سبحان الله وبحمده"
    };
    static final int[] TARGETS = {33, 99, 100, 1000, 0};
    static final String[] TARGET_LABELS = {"٣٣", "٩٩", "١٠٠", "١٠٠٠", "بدون حد"};

    final MainActivity a;
    Ring ring;
    TextView countView, totalView, phraseView, hintView;
    LinearLayout targetRow, phraseCard;

    Tasbeeh(MainActivity a) { this.a = a; }

    static SharedPreferences p(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }
    static int count(Context c) { return p(c).getInt("tbCount", 0); }
    static int total(Context c) { return p(c).getInt("tbTotal", 0); }
    static int target(Context c) { return p(c).getInt("tbTarget", 0); }
    static int phrase(Context c) { return p(c).getInt("tbPhrase", 0); }

    View build() {
        LinearLayout root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);

        TextView sub = a.text("اضغط على الدايرة تعدّ. العدد بيفضل محفوظ لو قفلت التطبيق.", 13, a.SUB, false);
        sub.setPadding(0, a.dp(4), 0, a.dp(18));
        root.addView(sub);

        LinearLayout c = a.card();

        phraseView = a.text(PHRASES[phrase(a)], 24, a.TXT, true);
        phraseView.setGravity(Gravity.CENTER);
        phraseView.setPadding(0, a.dp(6), 0, a.dp(4));
        c.addView(phraseView);

        TextView which = a.text("الذكر", 11, a.SUB, false);
        which.setGravity(Gravity.CENTER);
        c.addView(which);

        int size = a.dp(216);
        FrameLayout holder = new FrameLayout(a);
        ring = new Ring(a);
        holder.addView(ring, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        countView = a.text(MushafData.ar(count(a)), 52, a.TXT, true);
        countView.setGravity(Gravity.CENTER);
        holder.addView(countView, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        holder.setOnClickListener(v -> tap());
        holder.setOnLongClickListener(v -> { reset(); return true; });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(size, size);
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = a.dp(14);
        c.addView(holder, hlp);

        hintView = a.text("", 12, a.SUB, false);
        hintView.setGravity(Gravity.CENTER);
        hintView.setPadding(0, a.dp(10), 0, 0);
        c.addView(hintView);

        totalView = a.text("", 13, a.SUB, false);
        totalView.setGravity(Gravity.CENTER);
        totalView.setPadding(0, a.dp(12), 0, a.dp(4));
        c.addView(totalView);

        // تصفير ظاهر — مش إيماءة مخفية
        TextView resetBtn = a.text("تصفير العدّاد", 12.5f, a.SUB, true);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(0, a.dp(10), 0, a.dp(6));
        resetBtn.setOnClickListener(v -> reset());
        c.addView(resetBtn);
        root.addView(c);

        root.addView(a.section("العدد"));
        targetRow = new LinearLayout(a);
        root.addView(a.cardWrap(targetRow));

        root.addView(a.section("الذكر"));
        phraseCard = new LinearLayout(a);
        phraseCard.setOrientation(LinearLayout.VERTICAL);
        root.addView(a.cardWrap(phraseCard));

        android.widget.Button resetBtn = a.button("تصفير العدّاد", false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, a.dp(48));
        rlp.topMargin = a.dp(20);
        root.addView(resetBtn, rlp);
        resetBtn.setOnClickListener(v -> reset());

        TextView note = a.text("العدد الكلي بيزيد مع كل تسبيحة وبيتحفظ. التصفير بيرجّع عدّاد الجلسة بس، والكلي بيفضل زي ما هو.", 11, a.SUB, false);
        note.setLineSpacing(0, 1.3f);
        note.setPadding(0, a.dp(14), 0, 0);
        root.addView(note);

        buildTargets();
        buildPhrases();
        refresh();
        return sv;
    }

    void buildTargets() {
        a.chips(targetRow, TARGET_LABELS, target(a), i -> {
            p(a).edit().putInt("tbTarget", i).apply();
            p(a).edit().putInt("tbCount", 0).apply();
            buildTargets();
            refresh();
        });
    }

    void buildPhrases() {
        phraseCard.removeAllViews();
        a.chipsScroll(phraseCard, PHRASE_LABELS, phrase(a), i -> {
            p(a).edit().putInt("tbPhrase", i).apply();
            phraseView.setText(PHRASES[i]);
            buildPhrases();
        });
    }

    void tap() {
        int c = count(a) + 1;
        int t = total(a) + 1;
        p(a).edit().putInt("tbCount", c).putInt("tbTotal", t).apply();
        buzz(12);
        int goal = TARGETS[target(a)];
        if (goal > 0 && c == goal) {
            buzz(90);
            hintView.setText("تمّ العدد " + MushafData.ar(goal) + " ✓  —  كمّل براحتك");
        } else if (goal > 0 && c == goal + 1) {
            hintView.setText("");
        }
        refresh();
    }

    void reset() {
        p(a).edit().putInt("tbCount", 0).apply();
        hintView.setText("");
        buzz(20);
        refresh();
    }

    void refresh() {
        int c = count(a);
        // الصفر في خط النسخ بيتحسب نقطة صغيرة تبان زي أيقونة مكسورة، فبنحط تلميح مكانه لحد ما يبدأ العد
        if (c == 0) { countView.setTextSize(15); countView.setTextColor(a.SUB); countView.setText("اضغط للعدّ"); }
        else { countView.setTextSize(52); countView.setTextColor(a.TXT); countView.setText(MushafData.ar(c)); }
        totalView.setText("المجموع الكلي: " + MushafData.ar(total(a)));
        if (ring != null) ring.invalidate();
    }

    void buzz(int ms) {
        try {
            Vibrator v = (Vibrator) a.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(ms);
        } catch (Throwable ignored) { }
    }

    /** The counting circle: a quiet track with the count on top. */
    static class Ring extends View {
        final MainActivity a;
        final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ring(MainActivity a) {
            super(a);
            this.a = a;
            track.setStyle(Paint.Style.STROKE);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            float sw = a.dp(11);
            track.setStrokeWidth(sw);
            track.setColor(a.dark ? 0xFF123024 : 0xFFE4F4EC);
            arc.setStrokeWidth(sw);
            arc.setColor(a.ACC);
            float pad = sw / 2f + a.dp(2);
            RectF r = new RectF(pad, pad, w - pad, h - pad);
            cv.drawArc(r, 0, 360, false, track);
            int goal = TARGETS[Tasbeeh.target(a)];
            if (goal > 0) {
                float p = Math.min(1f, (float) Tasbeeh.count(a) / goal);
                if (p > 0) cv.drawArc(r, -90, 360f * p, false, arc);
            } else {
                float p = (Tasbeeh.count(a) % 100) / 100f;
                if (p > 0) cv.drawArc(r, -90, 360f * p, false, arc);
            }
        }
    }
}
