package com.elgonady.ayahwall;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Per-widget settings: theme and content type; the rotation interval is shared by all widgets. */
public class WidgetConfig extends Activity {
    int id, theme, type;
    boolean dark; int BG, CARD, TXT, SUB, ACC = 0xFF4F6F3A;

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setResult(RESULT_CANCELED);
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
        if (id == 0) { finish(); return; }
        dark = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        BG = dark ? 0xFF10150F : 0xFFF8F7F0; CARD = dark ? 0xFF1B231A : 0xFFEFEFE3; TXT = dark ? 0xFFE9EFE4 : 0xFF1F2B1B; SUB = dark ? 0xFFA9B8A2 : 0xFF64715C;
        if (dark) ACC = 0xFF6B8F4B;
        theme = NurWidget.theme(this, id); type = NurWidget.type(this, id);
        render();
    }

    GradientDrawable round(int c, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(r)); return g; }

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Fonts.get(this, 0), bold ? Typeface.BOLD : Typeface.NORMAL); return t;
    }

    void chips(LinearLayout parent, String[] labels, int sel, final java.util.function.IntConsumer cb) {
        LinearLayout row = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % 3 == 0) { row = new LinearLayout(this); LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2); rl.topMargin = dp(8); parent.addView(row, rl); }
            final int idx = i; boolean on = i == sel;
            TextView t = text(labels[i], 13, on ? Color.WHITE : TXT, on); t.setGravity(Gravity.CENTER);
            t.setBackground(round(on ? ACC : CARD, 22));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f); lp.setMarginEnd(dp(8));
            row.addView(t, lp);
            t.setOnClickListener(v -> { cb.accept(idx); render(); });
        }
    }

    void render() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(22), dp(36), dp(22), dp(24));
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG); sv.setFillViewport(true); sv.addView(root);
        root.addView(text("إعدادات الويدجت", 26, TXT, true));
        TextView s = text("اختار الشكل والمحتوى. اضغط على نص الويدجت في الشاشة لنص جديد.", 13, SUB, false); s.setPadding(0, dp(4), 0, dp(12)); root.addView(s);
        root.addView(text("الشكل", 14, ACC, true));
        LinearLayout a = new LinearLayout(this); a.setOrientation(LinearLayout.VERTICAL); root.addView(a);
        chips(a, NurWidget.THEMES, theme, i -> theme = i);
        TextView c = text("المحتوى", 14, ACC, true); c.setPadding(0, dp(20), 0, 0); root.addView(c);
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); root.addView(b);
        chips(b, NurWidget.TYPES, type, i -> type = i);
        TextView r = text("تغيير تلقائي (لكل الويدجتس)", 14, ACC, true); r.setPadding(0, dp(20), 0, 0); root.addView(r);
        LinearLayout d = new LinearLayout(this); d.setOrientation(LinearLayout.VERTICAL); root.addView(d);
        chips(d, NurWidget.INTERVALS, NurWidget.interval(this), i -> NurWidget.setInterval(this, i));
        TextView n = text("التغيير بيحصل بهدوء ومن غير ما يصحّي الموبايل.", 12, SUB, false); n.setPadding(0, dp(8), 0, 0); root.addView(n);
        View sp = new View(this); root.addView(sp, new LinearLayout.LayoutParams(1, 0, 1f));
        Button ok = new Button(this); ok.setText("حفظ"); ok.setAllCaps(false); ok.setTextColor(Color.WHITE); ok.setTextSize(16); ok.setTypeface(Fonts.get(this, 0), Typeface.BOLD);
        ok.setBackground(round(ACC, 26)); ok.setStateListAnimator(null);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, dp(54)); ol.topMargin = dp(24); root.addView(ok, ol);
        ok.setOnClickListener(v -> {
            NurWidget.save(this, id, theme, type);
            NurWidget.refreshAll(this, false); NurWidget.schedule(this);
            AppWidgetManager m = AppWidgetManager.getInstance(this);
            NurWidget.updateOne(this, m, id);
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
            finish();
        });
        setContentView(sv);
    }
}
