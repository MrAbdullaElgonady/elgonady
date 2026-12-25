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

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * "الصلاة على النبي ﷺ": the well-known forms, each one with its own counter and a
 * short fadl. Everything is offline and the counts are kept per form.
 * Text comes from assets/salawat.json, taken from حصن المسلم
 * (باب الصلاة على النبي بعد التشهد، وباب فضل الصلاة على النبي).
 */
public class SalawatPage {
    /** One form of الصلاة على النبي. */
    static class Form { String title = "", text = "", fadl = ""; }

    static List<Form> cache;
    static List<String> fadlCache;

    static synchronized List<Form> forms(Context c) {
        if (cache == null) {
            List<Form> l = new ArrayList<>();
            try {
                JSONObject o = new JSONObject(Ayat.read(c, "salawat.json"));
                JSONArray a = o.getJSONArray("forms");
                for (int i = 0; i < a.length(); i++) {
                    JSONObject f = a.getJSONObject(i);
                    Form x = new Form();
                    x.title = f.getString("title");
                    x.text = f.getString("text");
                    x.fadl = f.optString("fadl", "");
                    l.add(x);
                }
            } catch (Exception ignored) { }
            cache = l;
        }
        return cache;
    }

    static synchronized List<String> fadlList(Context c) {
        if (fadlCache == null) {
            List<String> l = new ArrayList<>();
            try {
                JSONObject o = new JSONObject(Ayat.read(c, "salawat.json"));
                JSONArray a = o.optJSONArray("fadl");
                if (a != null) for (int i = 0; i < a.length(); i++) l.add(a.getString(i));
            } catch (Exception ignored) { }
            fadlCache = l;
        }
        return fadlCache;
    }

    static final int[] TARGETS = {10, 100, 1000, 0};
    static final String[] TARGET_LABELS = {"١٠", "١٠٠", "١٠٠٠", "بدون حد"};

    final MainActivity a;
    LinearLayout box;
    int open = -1;
    Ring ring;
    TextView ringCount, totalView;

    SalawatPage(MainActivity a) { this.a = a; }

    static SharedPreferences p(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }
    static int count(Context c, int i) { return p(c).getInt("slw_c" + i, 0); }
    static int total(Context c, int i) { return p(c).getInt("slw_t" + i, 0); }
    static int goal(Context c, int i) { return p(c).getInt("slw_g" + i, 0); }

    View build() {
        LinearLayout root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);
        box = root;
        render();
        return sv;
    }

    void render() {
        if (box == null) return;
        box.removeAllViews();
        if (open < 0) list(); else detail(open);
    }

    // ---------------------------------------------------------------- the list of forms

    void list() {
        box.addView(a.text("الصلاة على النبي ﷺ", 26, a.TXT, true));
        TextView sub = a.text("صيغ من حصن المسلم  •  كل صيغة بعدّادها، والعدد بيتحفظ", 13, a.SUB, false);
        sub.setPadding(0, a.dp(4), 0, a.dp(14));
        box.addView(sub);

        List<String> fadl = fadlList(a);
        if (!fadl.isEmpty()) {
            LinearLayout fc = a.card();
            fc.addView(a.text("فضلها", 15, a.TXT, true));
            for (int i = 0; i < fadl.size(); i++) {
                TextView t = a.text(fadl.get(i), 14, a.SUB, false);
                t.setLineSpacing(0, 1.45f);
                t.setPadding(0, a.dp(i == 0 ? 8 : 12), 0, 0);
                fc.addView(t);
            }
            box.addView(fc);
        }

        List<Form> forms = forms(a);
        box.addView(a.section("الصيغ"));
        for (int i = 0; i < forms.size(); i++) {
            final int idx = i;
            Form f = forms.get(i);
            LinearLayout c = a.card();
            c.addView(a.text(f.title, 17, a.TXT, true));
            TextView pv = a.text(preview(f.text), 13, a.SUB, false);
            pv.setLineSpacing(0, 1.35f);
            pv.setPadding(0, a.dp(6), 0, a.dp(10));
            c.addView(pv);
            c.addView(a.text("المجموع: " + MushafData.ar(total(a, i)), 12, a.ACC, true));
            c.setOnClickListener(v -> { open = idx; render(); });
            box.addView(c);
        }

        TextView note = a.text("العدّاد بيفضل محفوظ لو قفلت التطبيق، وكل صيغة ليها عدّاد لوحدها. مفيش نت ولا حساب.", 11, a.SUB, false);
        note.setLineSpacing(0, 1.3f);
        note.setPadding(a.dp(4), a.dp(16), 0, 0);
        box.addView(note);
    }

    static String preview(String s) {
        String t = s == null ? "" : s.replace("\n", " ");
        return t.length() > 96 ? t.substring(0, 96) + "…" : t;
    }

    // ---------------------------------------------------------------- one form

    void detail(final int i) {
        List<Form> forms = forms(a);
        if (i < 0 || i >= forms.size()) { open = -1; list(); return; }
        Form f = forms.get(i);

        TextView back = a.text("‹  رجوع للصيغ", 13, a.ACC, true);
        back.setPadding(0, 0, 0, a.dp(10));
        back.setOnClickListener(v -> { open = -1; render(); });
        box.addView(back);

        box.addView(a.text(f.title, 22, a.TXT, true));

        LinearLayout tc = a.card();
        TextView t = a.text(f.text, 18, a.TXT, false);
        t.setLineSpacing(0, 1.5f);
        tc.addView(t);
        LinearLayout.LayoutParams tcl = new LinearLayout.LayoutParams(-1, -2);
        tcl.topMargin = a.dp(12);
        box.addView(tc, tcl);

        LinearLayout cc = a.card();
        int size = a.dp(200);
        FrameLayout holder = new FrameLayout(a);
        ring = new Ring(a);
        holder.addView(ring, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        ringCount = a.text(MushafData.ar(count(a, i)), 46, a.TXT, true);
        ringCount.setGravity(Gravity.CENTER);
        holder.addView(ringCount, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        holder.setOnClickListener(v -> tap(i));
        holder.setOnLongClickListener(v -> { resetCount(i); return true; });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(size, size);
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        cc.addView(holder, hlp);

        totalView = a.text("المجموع الكلي: " + MushafData.ar(total(a, i)), 13, a.SUB, false);
        totalView.setGravity(Gravity.CENTER);
        totalView.setPadding(0, a.dp(8), 0, 0);
        cc.addView(totalView);

        TextView resetBtn = a.text("تصفير العدّاد", 12.5f, a.SUB, true);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(0, a.dp(10), 0, a.dp(2));
        resetBtn.setOnClickListener(v -> resetCount(i));
        cc.addView(resetBtn);

        TextView hint = a.text("اضغط على الدايرة تعدّ، أو دوس «تصفير العدّاد» تبدأ من جديد.", 11, a.SUB, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, a.dp(6), 0, 0);
        cc.addView(hint);

        LinearLayout.LayoutParams ccl = new LinearLayout.LayoutParams(-1, -2);
        ccl.topMargin = a.dp(14);
        box.addView(cc, ccl);

        box.addView(a.section("العدد"));
        LinearLayout row = new LinearLayout(a);
        box.addView(a.cardWrap(row));
        a.chips(row, TARGET_LABELS, goal(a, i), k -> {
            p(a).edit().putInt("slw_g" + i, k).putInt("slw_c" + i, 0).apply();
            render();
        });

        if (f.fadl != null && f.fadl.length() > 0) {
            box.addView(a.section("الفضل"));
            LinearLayout fc = a.card();
            TextView ft = a.text(f.fadl, 14, a.SUB, false);
            ft.setLineSpacing(0, 1.45f);
            fc.addView(ft);
            box.addView(fc);
        }

        android.widget.Button reset = a.button("تصفير عدّاد الصيغة", false);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, a.dp(46));
        rl.topMargin = a.dp(16);
        box.addView(reset, rl);
        reset.setOnClickListener(v -> resetCount(i));
    }

    void tap(int i) {
        int c = count(a, i) + 1;
        p(a).edit().putInt("slw_c" + i, c).putInt("slw_t" + i, total(a, i) + 1).apply();
        buzz(10);
        if (ringCount != null) ringCount.setText(MushafData.ar(c));
        if (totalView != null) totalView.setText("المجموع الكلي: " + MushafData.ar(total(a, i)));
        if (ring != null) ring.invalidate();
    }

    void resetCount(int i) {
        p(a).edit().putInt("slw_c" + i, 0).apply();
        buzz(20);
        if (ringCount != null) ringCount.setText(MushafData.ar(0));
        if (totalView != null) totalView.setText("المجموع الكلي: " + MushafData.ar(total(a, i)));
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
    class Ring extends View {
        final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ring(MainActivity a) {
            super(a);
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
            int g = TARGETS[goal(a, open)];
            int c = count(a, open);
            float p = g > 0 ? Math.min(1f, (float) c / g) : (c % 100) / 100f;
            if (p > 0) cv.drawArc(r, -90, 360f * p, false, arc);
        }
    }
}
