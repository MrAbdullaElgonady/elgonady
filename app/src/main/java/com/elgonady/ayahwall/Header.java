package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Deep-green app header with a faint eight-pointed-star lattice (drawn once, cached as a bitmap). */
public class Header extends FrameLayout {
    final int base, top; Bitmap pat; int pw, ph; public View menuBtn;
    public Header(Context c, int base, int top, int gold, Typeface tf) {
        super(c); this.base = base; this.top = top; setWillNotDraw(false);
        float d = c.getResources().getDisplayMetrics().density;
        TextView t = new TextView(c); t.setText("نور الجنيدي"); t.setTextColor(Color.WHITE); t.setTextSize(21); t.setTypeface(tf, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        TextView s = new TextView(c); s.setText("آيات وأذكار هادية على شاشتك"); s.setTextColor(gold); s.setTextSize(11.5f); s.setTypeface(tf);
        android.widget.LinearLayout col = new android.widget.LinearLayout(c); col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.addView(t); col.addView(s);
        TextView menu = new TextView(c); menu.setText("\u2630"); menu.setTextColor(Color.WHITE); menu.setTextSize(21);
        menu.setGravity(Gravity.CENTER); menu.setPadding((int) (12 * d), (int) (8 * d), (int) (12 * d), (int) (8 * d));
        LayoutParams lm0 = new LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lm0.setMarginStart((int) (8 * d)); addView(menu, lm0); menuBtn = menu;
        LayoutParams lp = new LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.setMarginStart((int) (52 * d)); addView(col, lp);
        TextView m = new TextView(c); m.setText("﷽"); m.setTextColor(gold); m.setTextSize(26);
        LayoutParams lm = new LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END); lm.setMarginEnd((int) (20 * d)); addView(m, lm);
    }
    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        if (pat == null || pw != w || ph != h) {
            pw = w; ph = h; pat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(pat);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0, 0, w, h, top, base, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p);
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * getResources().getDisplayMetrics().density);
            p.setColor(0x22E8D9A8);
            float s = h * 0.62f;
            for (float cy = -s * 0.2f; cy < h + s; cy += s) for (float cx = (((int) (cy / s)) % 2 == 0 ? 0 : s / 2); cx < w + s; cx += s) {
                Path a = new Path(); float r = s * 0.42f;
                a.moveTo(cx - r, cy - r); a.lineTo(cx + r, cy - r); a.lineTo(cx + r, cy + r); a.lineTo(cx - r, cy + r); a.close();
                c.drawPath(a, p);
                c.save(); c.rotate(45, cx, cy); c.drawPath(a, p); c.restore();
            }
        }
        cv.drawBitmap(pat, 0, 0, null);
    }
}
