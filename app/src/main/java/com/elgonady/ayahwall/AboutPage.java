package com.elgonady.ayahwall;

import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.io.InputStream;

/** The "عن" tab: about the teacher, about the app, policies. Policy text comes from assets/privacy.md (same file as docs/privacy.md). */
public class AboutPage {
    final MainActivity a;
    public AboutPage(MainActivity a) { this.a = a; }

    View build() {
        LinearLayout root = new LinearLayout(a);
        ScrollView sv = a.scroll(root);

        // ---- about the teacher (only facts found in the platform repo: public/llms.txt)
        root.addView(a.section("عن عبدالله الجنيدي"));
        LinearLayout t = a.card();
        t.addView(a.text("الأستاذ عبدالله الجنيدي", 18, a.TXT, true));
        TextView d = a.text("مالك ومشرف تطبيق «نور الجنيدي» ومنصة الجنيدي التعليمية، المتخصصة في تدريس اللغة العربية: النحو والصرف والبلاغة والأدب والنصوص والتعبير والقراءة، وبرامج التأسيس لطلاب مصر في المراحل الابتدائية والإعدادية والثانوية.", 14, a.TXT, false);
        d.setLineSpacing(0, 1.3f); d.setPadding(0, a.dp(8), 0, a.dp(6)); t.addView(d);
        TextView d2 = a.text("المنصة فيها حصص مباشرة، بنك أسئلة وامتحانات إلكترونية، وألعاب نحو ولغة، وبتشتغل على الويب والأندرويد والآيفون وويندوز.", 13, a.SUB, false);
        d2.setLineSpacing(0, 1.25f); d2.setPadding(0, 0, 0, a.dp(12)); t.addView(d2);
        Button site = a.button("زيارة منصة الجنيدي التعليمية", true);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, a.dp(46)); t.addView(site, sl);
        site.setOnClickListener(v -> open("https://elgonady.com"));
        Button wa = a.button("تواصل معنا على واتساب", false);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, a.dp(46)); wl.topMargin = a.dp(8); t.addView(wa, wl);
        wa.setOnClickListener(v -> open("https://wa.me/201507952002"));
        root.addView(t);

        // ---- about the app
        root.addView(a.section("عن التطبيق"));
        LinearLayout p = a.card();
        TextView ver = a.text("نور الجنيدي  •  الإصدار " + a.verName(), 16, a.TXT, true);
        // سجل الأعطال أداة تشخيص — مخفي ورا ٧ ضغطات على سطر الإصدار
        final int[] taps = {0};
        ver.setOnClickListener(v -> { if (++taps[0] >= 7) { taps[0] = 0; showCrash(a); } });
        p.addView(ver);
        String[] feats = {
            "خلفية وشاشة قفل بآيات من القرآن كله (٦٢٣٦ آية) بتتغيّر هادي.",
            "ودجات للشاشة الرئيسية بأحجام مختلفة وألوان، وبتتبدّل لوحدها بهدوء.",
            "مواعيد الصلاة والقبلة والأذان على موبايلك.",
            "تذكرة اختيارية بعد فتح الموبايل: ذكر أو صلاة على النبي أو آية أو حديث أو بسملة، وممكن تتنطق بصوت هادي.",
            "كل حاجة من غير حسابات ومن غير إنترنت (غير التحديث لو طلبته)."};
        for (String f : feats) { TextView x = a.text("•  " + f, 13, a.SUB, false); x.setLineSpacing(0, 1.25f); x.setPadding(0, a.dp(6), 0, 0); p.addView(x); }
        final TextView ck = a.text("شوف فيه تحديث؟", 14, a.ACC, true); ck.setGravity(Gravity.CENTER); ck.setPadding(0, a.dp(16), 0, 0);
        p.addView(ck);
        ck.setOnClickListener(v -> { ck.setText("بيدوّر..."); Updater.check(a, true, (info, err) -> {
            if (info != null) { a.showUpdate(info); ck.setText("فيه تحديث جديد في أول تبويب الخلفية"); }
            else ck.setText(err != null ? err + ". حاول تاني" : "أنت على آخر إصدار ✓"); }); });
        root.addView(p);

        // ---- support (optional, nothing is locked behind it)
        root.addView(a.section("ادعم التطبيق"));
        root.addView(Support.card(a));

        // ---- policies
        root.addView(a.section("السياسات والشروط"));
        LinearLayout pol = a.card();
        String md = readAsset("privacy.md");
        LinearLayout curBox = pol; boolean lic = false;
        for (String line : md.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("# ")) continue;
            if (line.startsWith("## ")) {
                String title = line.substring(3);
                if (title.equals("حقوق وتراخيص")) {
                    lic = true;
                    final LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL); box.setVisibility(View.GONE);
                    final TextView h = a.text("▸  " + title, 15, a.dark ? 0xFF34D399 : 0xFF06553A, true); h.setPadding(0, a.dp(18), 0, a.dp(4));
                    h.setOnClickListener(v -> { boolean open = box.getVisibility() == View.GONE; box.setVisibility(open ? View.VISIBLE : View.GONE); h.setText((open ? "▾  " : "▸  ") + "حقوق وتراخيص"); });
                    pol.addView(h); pol.addView(box); curBox = box; continue;
                }
                TextView h = a.text(title, 15, a.dark ? 0xFF34D399 : 0xFF06553A, true); h.setPadding(0, a.dp(14), 0, a.dp(2)); curBox.addView(h);
            } else {
                String s = line.startsWith("- ") ? "•  " + line.substring(2) : line;
                TextView x = a.text(s, lic ? 12 : 13, a.SUB, false); x.setLineSpacing(0, 1.25f); x.setPadding(0, a.dp(5), 0, 0); curBox.addView(x);
            }
        }
        root.addView(pol);
        return sv;
    }

    void open(String u) { try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) { } }

    String readAsset(String n) {
        try (InputStream in = a.getAssets().open(n)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[4096]; int k;
            while ((k = in.read(b)) > 0) o.write(b, 0, k); return o.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    /** Hidden: long-press the version line to read the last crash. */
    void showCrash(final MainActivity a) {
        String c = Crash.last(a);
        if (c == null || c.isEmpty()) {
            new android.app.AlertDialog.Builder(a).setTitle("مفيش أخطاء مسجّلة").setMessage("آخر مرة اتقفل فيها التطبيق بشكل مفاجئ هتتسجل هنا.").setPositiveButton("تمام", null).show();
            return;
        }
        android.widget.TextView t = new android.widget.TextView(a);
        t.setText(c); t.setTextSize(10); t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setTextIsSelectable(true); t.setPadding(a.dp(16), a.dp(8), a.dp(16), a.dp(8));
        android.widget.ScrollView s = new android.widget.ScrollView(a); s.addView(t);
        new android.app.AlertDialog.Builder(a).setTitle("آخر خطأ").setView(s)
            .setPositiveButton("امسح", (d, w) -> Crash.clear(a))
            .setNegativeButton("إغلاق", null).show();
    }
}
