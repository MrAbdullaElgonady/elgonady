package com.elgonady.ayahwall;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    interface Pick { void on(int i); }

    boolean dark; int BG, CARD, TXT, SUB, ACC;
    ImageView preview; LinearLayout themeRow, targetRow, intervalRow;
    int selTheme, selTarget, selInterval; boolean auto;
    Bitmap[] thumbs; TextView batteryStatus;

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    GradientDrawable round(int color, float r, int stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(r));
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }

    void clip(View v, final float r) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(r)); }
        });
        v.setClipToOutline(true);
    }

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Renderer.font(this), bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        return t;
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        BG = dark ? 0xFF0F1613 : 0xFFF5F2EB; CARD = dark ? 0xFF18231E : 0xFFFFFFFF;
        TXT = dark ? 0xFFE8F0EB : 0xFF1F2E27; SUB = dark ? 0xFF9DB2A8 : 0xFF6B7C73;
        selTheme = Prefs.theme(this); selTarget = Prefs.target(this); selInterval = Prefs.interval(this); auto = Prefs.auto(this);
        ACC = accent();
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        if (!dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        sv.addView(root);

        TextView title = text("آيات على الشاشة", 26, TXT, true);
        root.addView(title);
        TextView sub = text("خلفيات هادئة بآيات من القرآن الكريم", 14, SUB, false);
        sub.setPadding(0, dp(4), 0, dp(18));
        root.addView(sub);

        // preview
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int pw = (int) (dm.widthPixels * 0.5f), ph = (int) (pw * 16f / 9f);
        FrameLayout pcard = new FrameLayout(this);
        pcard.setBackground(round(CARD, 24, 0, 0)); pcard.setPadding(dp(14), dp(14), dp(14), dp(14));
        preview = new ImageView(this); preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        clip(preview, 18);
        pcard.addView(preview, new FrameLayout.LayoutParams(pw, ph, Gravity.CENTER));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(pcard, pl);
        TextView hint = text("اضغط على المعاينة لآية تانية", 12, SUB, false);
        hint.setGravity(Gravity.CENTER); hint.setPadding(0, dp(8), 0, dp(16));
        root.addView(hint);
        preview.setOnClickListener(v -> refreshPreview());

        root.addView(section("الثيم"));
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        themeRow = new LinearLayout(this); themeRow.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(themeRow); root.addView(hs);

        root.addView(section("مكان الخلفية"));
        targetRow = new LinearLayout(this); root.addView(targetRow);

        root.addView(section("التغيير التلقائي"));
        final Switch sw = new Switch(this);
        sw.setText("شغّل التغيير التلقائي"); sw.setTextColor(TXT); sw.setTextSize(15);
        sw.setTypeface(Renderer.font(this)); sw.setChecked(auto);
        root.addView(sw);
        intervalRow = new LinearLayout(this); intervalRow.setPadding(0, dp(10), 0, 0); root.addView(intervalRow);
        sw.setOnCheckedChangeListener((b, on) -> { auto = on; Prefs.setAuto(this, on); schedule(); if (on && !ignoring()) explainBattery(); });

        root.addView(section("حماية من إيقاف التطبيق"));
        LinearLayout bcard = new LinearLayout(this);
        bcard.setOrientation(LinearLayout.VERTICAL); bcard.setPadding(dp(16), dp(14), dp(16), dp(16));
        bcard.setBackground(round(CARD, 18, 0, 0));
        batteryStatus = text("", 14, TXT, true);
        bcard.addView(batteryStatus);
        TextView bwhy = text("الموبايل ساعات بيقفل التطبيقات في الخلفية فالخلفية بتفضل ثابتة. استثناء البطارية بيخلّي التغيير التلقائي يشتغل.", 12, SUB, false);
        bwhy.setPadding(0, dp(6), 0, dp(10)); bcard.addView(bwhy);
        Button b1 = new Button(this); b1.setText("استثناء من توفير البطارية"); b1.setAllCaps(false);
        b1.setTypeface(Renderer.font(this)); b1.setOnClickListener(v -> requestExemption());
        bcard.addView(b1);
        TextView hintB = text(brandHint(), 12, TXT, false); hintB.setPadding(0, dp(10), 0, dp(6)); bcard.addView(hintB);
        Button b2 = new Button(this); b2.setText("افتح إعدادات التطبيق/التشغيل التلقائي"); b2.setAllCaps(false);
        b2.setTypeface(Renderer.font(this)); b2.setOnClickListener(v -> openBrandSettings());
        bcard.addView(b2);
        root.addView(bcard);

        Button now = new Button(this);
        now.setText("طبّق الآن"); now.setTextColor(Color.WHITE); now.setTextSize(16);
        now.setTypeface(Renderer.font(this), android.graphics.Typeface.BOLD);
        now.setBackground(round(ACC, 16, 0, 0)); now.setAllCaps(false);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        bl.topMargin = dp(22);
        root.addView(now, bl);
        now.setOnClickListener(v -> new Thread(() -> {
            String msg;
            try { Applier.apply(this); msg = "تم تغيير الخلفية"; }
            catch (Exception e) { msg = "حصل خطأ: " + e.getMessage(); }
            final String m = msg;
            runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
        }).start());

        TextView note = text("نص الآيات: الرسم العثماني من Tanzil عبر api.alquran.cloud • الخط: Noto Naskh Arabic", 11, SUB, false);
        note.setPadding(0, dp(18), 0, 0);
        root.addView(note);
        setContentView(sv);

        buildTargets(); buildIntervals(); buildThemes();
        new Thread(() -> {
            try {
                thumbs = new Bitmap[Themes.ALL.length];
                JSONObject a = Renderer.all(this).getJSONObject(4 < Renderer.all(this).length() ? 40 : 0);
                for (int i = 0; i < thumbs.length; i++) thumbs[i] = Renderer.render(this, 180, 320, Themes.ALL[i], a, 7);
                runOnUiThread(this::buildThemes);
            } catch (Exception ignored) { }
        }).start();
        refreshPreview();
    }

    int accent() { return selTheme >= 0 ? Themes.ALL[selTheme].light ? 0xFF2F6B57 : darken(Themes.ALL[selTheme].bottom) : 0xFF2F6B57; }
    int darken(int c) { return Color.rgb((int) (Color.red(c) * 0.75f), (int) (Color.green(c) * 0.75f), (int) (Color.blue(c) * 0.75f)); }

    TextView section(String s) {
        TextView t = text(s, 16, TXT, true); t.setPadding(0, dp(18), 0, dp(10)); return t;
    }

    void refreshPreview() {
        final int t = selTheme >= 0 ? selTheme : (int) (Math.random() * Themes.ALL.length);
        new Thread(() -> {
            try {
                Bitmap b = Renderer.render(this, 360, 640, Themes.ALL[t], Renderer.randomAyah(this), System.nanoTime());
                runOnUiThread(() -> preview.setImageBitmap(b));
            } catch (Exception ignored) { }
        }).start();
    }

    void chips(LinearLayout row, String[] labels, int sel, final Pick cb) {
        row.removeAllViews();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i; boolean on = i == sel;
            TextView t = text(labels[i], 14, on ? Color.WHITE : TXT, on);
            t.setGravity(Gravity.CENTER);
            t.setBackground(round(on ? ACC : CARD, 14, 0, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
            lp.setMarginEnd(dp(i == labels.length - 1 ? 0 : 8));
            row.addView(t, lp);
            t.setOnClickListener(v -> cb.on(idx));
        }
    }

    void buildTargets() {
        chips(targetRow, Prefs.TARGETS, selTarget, i -> { selTarget = i; Prefs.setTarget(this, i); buildTargets(); });
    }

    void buildIntervals() {
        chips(intervalRow, Prefs.INTERVALS, selInterval, i -> { selInterval = i; Prefs.setInterval(this, i); buildIntervals(); if (auto) schedule(); });
    }

    void buildThemes() {
        themeRow.removeAllViews();
        int n = Themes.ALL.length;
        for (int i = -1; i < n; i++) {
            final int idx = i; boolean on = i == selTheme;
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(6), dp(6), dp(6), dp(6));
            cell.setBackground(round(on ? CARD : 0x00000000, 16, on ? 2 : 0, ACC));
            ImageView iv = new ImageView(this); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); clip(iv, 12);
            if (i < 0) {
                iv.setBackground(round(dark ? 0xFF2A3A32 : 0xFFDDE6E0, 12, 0, 0));
            } else if (thumbs != null && thumbs[i] != null) iv.setImageBitmap(thumbs[i]);
            else iv.setBackgroundColor(Themes.ALL[i].top);
            cell.addView(iv, new LinearLayout.LayoutParams(dp(72), dp(128)));
            TextView lbl = text(i < 0 ? "عشوائي" : Themes.ALL[i].name, 12, TXT, on); lbl.setGravity(Gravity.CENTER);
            lbl.setPadding(0, dp(4), 0, 0);
            cell.addView(lbl);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(86), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            themeRow.addView(cell, lp);
            cell.setOnClickListener(v -> { selTheme = idx; Prefs.setTheme(this, idx); ACC = accent(); buildThemes(); refreshPreview(); buildTargets(); buildIntervals(); });
        }
    }

    void schedule() {
        if (!auto) { Scheduler.cancel(this); return; }
        Scheduler.schedule(this);
        Toast.makeText(this, "التغيير التلقائي: كل " + Prefs.INTERVALS[selInterval], Toast.LENGTH_SHORT).show();
    }

    @Override protected void onResume() {
        super.onResume();
        if (auto) Scheduler.schedule(this); // self-heal if the system dropped the jobs
        updateBattery();
    }

    boolean ignoring() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    void updateBattery() {
        if (batteryStatus == null) return;
        boolean ok = ignoring();
        batteryStatus.setText(ok ? "✓ التطبيق مستثنى من توفير البطارية" : "⚠ التطبيق متقيّد بتوفير البطارية");
        batteryStatus.setTextColor(ok ? 0xFF2F8F5B : 0xFFC77A1E);
    }

    String brandHint() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase();
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco"))
            return "شاومي: فعّل «التشغيل التلقائي» (Autostart) للتطبيق، وبعدها من «توفير البطارية» اختار للتطبيق «بدون قيود».";
        if (m.contains("samsung"))
            return "سامسونج: الإعدادات > البطارية > حدود استخدام الخلفية > «التطبيقات التي لا تنام أبداً» وضيف التطبيق.";
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus"))
            return "أوبو/ريلمي/ون بلس: فعّل «السماح بالتشغيل التلقائي» و«السماح بالنشاط في الخلفية» للتطبيق.";
        if (m.contains("vivo") || m.contains("iqoo"))
            return "فيفو: فعّل «التشغيل التلقائي» و«استهلاك عالي للطاقة في الخلفية» للتطبيق.";
        if (m.contains("huawei") || m.contains("honor"))
            return "هواوي/هونر: إدارة التشغيل > التطبيق > إدارة يدوية، وفعّل التشغيل التلقائي والخلفية.";
        return "لو الخلفية بتتوقف: من إعدادات الموبايل خلّي بطارية التطبيق «بدون قيود» وفعّل التشغيل التلقائي لو موجود.";
    }

    void explainBattery() {
        new AlertDialog.Builder(this)
            .setTitle("عشان الخلفية تتغير فعلاً")
            .setMessage("الموبايل بيقفل التطبيقات في الخلفية فالتغيير التلقائي ممكن يقف. اسمح للتطبيق بالاستثناء من توفير البطارية.\n\n" + brandHint())
            .setPositiveButton("افتح الإعدادات", (d, w) -> requestExemption())
            .setNegativeButton("بعدين", null).show();
    }

    void requestExemption() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e2) { openAppDetails(); }
        }
    }

    void openBrandSettings() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase();
        try {
            if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) {
                Intent i = new Intent().setComponent(new ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"));
                startActivity(i); return;
            }
        } catch (Exception ignored) { }
        openAppDetails();
    }

    void openAppDetails() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        catch (Exception ignored) { }
    }
}
