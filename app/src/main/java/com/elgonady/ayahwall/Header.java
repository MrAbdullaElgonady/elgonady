package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Deep-green app header with a faint eight-pointed-star lattice (drawn once, cached as a bitmap). */
public class Header extends FrameLayout {
    final int base, top; Bitmap pat; int pw, ph; public View menuBtn; public TextView helpBtn;
    public Header(Context c, int base, int top, int gold, Typeface tf) {
        super(c); this.base = base; this.top = top; setWillNotDraw(false);
        float d = c.getResources().getDisplayMetrics().density;
        TextView t = new TextView(c); t.setText("نور الجنيدي"); t.setTextColor(Color.WHITE); t.setTextSize(21); t.setTypeface(tf, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        TextView s = new TextView(c); s.setText("آيات وأذكار هادية على شاشتك"); s.setTextColor(gold); s.setTextSize(11.5f); s.setTypeface(tf);
        android.widget.LinearLayout col = new android.widget.LinearLayout(c); col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.addView(t); col.addView(s);
        Glyph menu = new Glyph(c, Glyph.MENU, Color.WHITE);
        int gs = (int) (44 * d);
        LayoutParams lm0 = new LayoutParams(gs, gs, Gravity.CENTER_VERTICAL | Gravity.START);
        lm0.setMarginStart((int) (6 * d)); addView(menu, lm0); menuBtn = menu;
        LayoutParams lp = new LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START);
        lp.setMarginStart((int) (52 * d)); addView(col, lp);
        // «؟» ثابت في كل الشاشات — بيفتح تعليمات القسم الحالي
        helpBtn = new TextView(c);
        helpBtn.setText("؟");
        helpBtn.setTextColor(Color.WHITE);
        helpBtn.setTextSize(16);
        helpBtn.setTypeface(tf, Typeface.BOLD);
        helpBtn.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable hb = new android.graphics.drawable.GradientDrawable();
        hb.setColor(0x33FFFFFF);
        hb.setCornerRadius(22 * d);
        helpBtn.setBackground(hb);
        // «؟» و«﷽» في صندوق واحد في الطرف: قبل كده كانوا بيتركبوا فوق بعض على الشاشات الضيقة
        TextView m = new TextView(c); m.setText("﷽"); m.setTextColor(gold); m.setTextSize(22);
        android.widget.LinearLayout endBox = new android.widget.LinearLayout(c);
        endBox.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        endBox.setGravity(Gravity.CENTER_VERTICAL);
        endBox.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        endBox.addView(helpBtn, new android.widget.LinearLayout.LayoutParams((int) (36 * d), (int) (36 * d)));
        android.widget.LinearLayout.LayoutParams mlp = new android.widget.LinearLayout.LayoutParams(-2, -2);
        mlp.setMarginStart((int) (10 * d));
        endBox.addView(m, mlp);
        LayoutParams lh = new LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END);
        lh.setMarginEnd((int) (16 * d));
        addView(endBox, lh);
    }
    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        if (pat == null || pw != w || ph != h) {
            pw = w; ph = h; pat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(pat);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0, 0, w, h, top, base, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p);
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * getResources().getDisplayMetrics().density);
            p.setColor(0x22E9C46A);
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

    /** نفس خلفية الهيدر (تدرّج + نقش النجمة) كـDrawable — للشاشات اللي بتبني شريطها بنفسها، زي القارئ. */
    public static Drawable bg(final Context c, final int base, final int top) {
        return new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path star = new Path();
            @Override public void draw(Canvas cv) {
                int w = getBounds().width(), h = getBounds().height();
                if (w <= 0 || h <= 0) return;
                cv.save();
                cv.translate(getBounds().left, getBounds().top);
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 0, w, h, top, base, Shader.TileMode.CLAMP));
                cv.drawRect(0, 0, w, h, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.1f * c.getResources().getDisplayMetrics().density);
                p.setColor(0x22E9C46A);
                float s = h * 0.62f;
                for (float cy = -s * 0.2f; cy < h + s; cy += s)
                    for (float cx = (((int) (cy / s)) % 2 == 0 ? 0 : s / 2); cx < w + s; cx += s) {
                        float r = s * 0.42f;
                        star.reset();
                        star.moveTo(cx - r, cy - r); star.lineTo(cx + r, cy - r);
                        star.lineTo(cx + r, cy + r); star.lineTo(cx - r, cy + r); star.close();
                        cv.drawPath(star, p);
                        cv.save(); cv.rotate(45, cx, cy); cv.drawPath(star, p); cv.restore();
                    }
                cv.restore();
            }
            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter cf) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
        };
    }
}
