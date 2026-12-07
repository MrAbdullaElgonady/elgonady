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
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * "بعد الصلاة": the adhkar said right after every prayer, each one with a counter,
 * and the dua between the adhan and the iqama. Texts come from assets/salah_adhkar.json,
 * taken from حصن المسلم (باب الأذكار بعد السلام من الصلاة، وباب أذكار الآذان).
 * Offline, no accounts.
 */
public class SalahAdhkar {
    /** One dhikr: text, target count, and a small label. */
    static class Item { String text = "", label = ""; int n = 1; }

    static class Data {
        List<Item> after = new ArrayList<>();
        List<Item> tasbeeh = new ArrayList<>();
        List<Item> between = new ArrayList<>();
    }

    static Data cache;

    static synchronized Data load(Context c) {
        if (cache == null) {
            Data d = new Data();
            try {
                JSONObject o = new JSONObject(Ayat.read(c, "salah_adhkar.json"));
                read(o.optJSONArray("after"), d.after, false);
                read(o.optJSONArray("tasbeeh"), d.tasbeeh, true);
                read(o.optJSONArray("between"), d.between, true);
            } catch (Exception ignored) { }
            cache = d;
        }
        return cache;
    }

    static void read(JSONArray a, List<Item> out, boolean withLabel) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Item it = new Item();
            it.text = o.optString("text", "");
            it.n = o.optInt("n", 1);
            if (withLabel) it.label = o.optString("label", "");
            if (it.text.length() > 0) out.add(it);
        }
    }

    static SharedPreferences p(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }

    static String dayKey() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    }

    static int progress(Context c, String k) {
        SharedPreferences sp = p(c);
        if (!dayKey().equals(sp.getString("sldDay", ""))) return 0;
        return sp.getInt("sld_" + k, 0);
    }

    static void setProgress(Context c, String k, int v) {
        SharedPreferences sp = p(c);
        SharedPreferences.Editor e = sp.edit();
        if (!dayKey().equals(sp.getString("sldDay", ""))) {
            for (Map.Entry<String, ?> en : sp.getAll().entrySet()) {
                if (en.getKey().startsWith("sld_")) e.remove(en.getKey());
            }
            e.putString("sldDay", dayKey());
        }
        e.putInt("sld_" + k, v);
        e.apply();
    }

    /** The section that lives inside the prayer page. */
    static void addTo(final MainActivity a, LinearLayout root) {
        Data d = load(a);
        root.addView(a.section("بعد الصلاة"));

        LinearLayout head = a.card();
        head.addView(a.text("أذكار بعد كل صلاة", 15, a.TXT, true));
        TextView intro = a.text("ابدأ بالاستغفار وبعدين التسبيح. العدّاد بيرجع من جديد كل يوم، ومفيش نت ولا حساب.", 12, a.SUB, false);
        intro.setLineSpacing(0, 1.35f);
        intro.setPadding(0, a.dp(6), 0, 0);
        head.addView(intro);
        root.addView(head);

        final LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        root.addView(box);
        render(a, box, d);

        if (!d.between.isEmpty()) {
            root.addView(a.section("بين الأذان والإقامة"));
            for (int i = 0; i < d.between.size(); i++) {
                Item it = d.between.get(i);
                LinearLayout c = a.card();
                if (it.label.length() > 0) c.addView(a.text(it.label, 14, a.TXT, true));
                TextView t = a.text(it.text, 15, a.SUB, false);
                t.setLineSpacing(0, 1.45f);
                t.setPadding(0, a.dp(6), 0, 0);
                c.addView(t);
                root.addView(c);
            }
        }
    }

    static void render(final MainActivity a, final LinearLayout box, Data d) {
        box.removeAllViews();
        int done = 0;
        for (int i = 0; i < d.after.size(); i++) {
            Item it = d.after.get(i);
            int target = Math.max(1, it.n);
            int have = Math.min(target, progress(a, "a" + i));
            if (have >= target) done++;
            box.addView(item(a, box, d, it.text, "a" + i, target, have, 17));
        }

        if (!d.tasbeeh.isEmpty()) {
            TextView th = a.text("تسبيح بعد الصلاة", 15, a.TXT, true);
            th.setPadding(a.dp(4), a.dp(20), 0, a.dp(8));
            box.addView(th);
            for (int i = 0; i < d.tasbeeh.size(); i++) {
                Item it = d.tasbeeh.get(i);
                int target = Math.max(1, it.n);
                int have = Math.min(target, progress(a, "t" + i));
                box.addView(item(a, box, d, it.text, "t" + i, target, have, 22));
            }
            TextView note = a.text("العدد من حصن المسلم: سبحان الله والحمد لله والله أكبر ثلاثاً وثلاثين، وتكمّل المية بالتهليل.", 11, a.SUB, false);
            note.setLineSpacing(0, 1.3f);
            note.setPadding(a.dp(4), a.dp(10), 0, 0);
            box.addView(note);
        }

        TextView sum = a.text("خلّصت " + MushafData.ar(done) + " من " + MushafData.ar(d.after.size()), 12, a.SUB, false);
        sum.setPadding(a.dp(4), a.dp(14), 0, 0);
        box.addView(sum);
    }

    static View item(final MainActivity a, final LinearLayout box, final Data d, String text, final String key, final int target, int have, float size) {
        final boolean finished = have >= target;
        LinearLayout c = a.card();
        if (finished) c.setBackground(a.round(a.dark ? 0xFF24361F : 0xFFF3F7EA, 26, 1, a.ACC));

        TextView t = a.text(text, size, a.TXT, false);
        t.setLineSpacing(0, 1.45f);
        c.addView(t);

        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, a.dp(10), 0, 0);

        TextView cnt = a.text(finished ? "تمّ ✓" : MushafData.ar(have) + " / " + MushafData.ar(target), 13, finished ? a.ACC : a.SUB, true);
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
            int now = progress(a, key);
            if (now >= target) return;
            int next = now + 1;
            setProgress(a, key, next);
            buzz(a, next >= target ? 60 : 10);
            render(a, box, d);
        };
        c.setOnClickListener(tap);
        for (int k = 0; k < row.getChildCount(); k++) row.getChildAt(k).setOnClickListener(tap);
        return c;
    }

    static void buzz(Context c, int ms) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(ms);
        } catch (Throwable ignored) { }
    }
}
