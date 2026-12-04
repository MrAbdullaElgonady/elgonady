package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small vector glyphs drawn in code (hamburger, bookmark star) so they never depend on a font or on fallback glyphs. */
public class Glyph extends View {
    public static final int MENU = 0, STAR = 1, STAR_ON = 2, FULL = 3, FULL_EXIT = 4, PLAY = 5, CHECK = 6;

    int kind;
    int color = Color.WHITE;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();

    public Glyph(Context c, int kind, int color) {
        super(c);
        this.kind = kind;
        this.color = color;
        int pad = dp(10);
        setPadding(pad, pad, pad, pad);
        setMinimumWidth(dp(44));
        setMinimumHeight(dp(44));
        setClickable(true);
    }

    public void setKind(int k) { kind = k; invalidate(); }
    public void setGlyphColor(int c) { color = c; invalidate(); }

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** A plain View measures to the whole parent under wrap_content; force a fixed 44dp touch box. */
    @Override protected void onMeasure(int wSpec, int hSpec) {
        int size = dp(44);
        setMeasuredDimension(resolveSize(size, wSpec), resolveSize(size, hSpec));
    }

    @Override protected void onDraw(Canvas cv) {
        int l = getPaddingLeft(), t = getPaddingTop(), r = getWidth() - getPaddingRight(), b = getHeight() - getPaddingBottom();
        float cx = (l + r) / 2f, cy = (t + b) / 2f;
        float s = Math.min(r - l, b - t);
        if (s <= 0) return;
        p.setColor(color);
        if (kind == MENU) {
            p.setStyle(Paint.Style.FILL);
            float bw = s, bh = Math.max(dp(2), s * 0.10f), gap = s * 0.28f;
            float x0 = cx - bw / 2f, y0 = cy - gap - bh / 2f;
            for (int i = 0; i < 3; i++) cv.drawRoundRect(x0, y0 + i * gap, x0 + bw, y0 + i * gap + bh, bh / 2f, bh / 2f, p);
        } else if (kind == CHECK) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(dp(2f), s * 0.12f));
            p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            path.reset();
            path.moveTo(cx - s * 0.32f, cy + s * 0.02f);
            path.lineTo(cx - s * 0.10f, cy + s * 0.24f);
            path.lineTo(cx + s * 0.34f, cy - s * 0.24f);
            cv.drawPath(path, p);
        } else if (kind == PLAY) {
            p.setStyle(Paint.Style.FILL);
            float h2 = s * 0.44f, w2 = s * 0.38f;
            path.reset();
            path.moveTo(cx - w2 / 2f, cy - h2 / 2f);
            path.lineTo(cx + w2 / 2f, cy);
            path.lineTo(cx - w2 / 2f, cy + h2 / 2f);
            path.close();
            cv.drawPath(path, p);
        } else if (kind == FULL || kind == FULL_EXIT) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(dp(1.8f), s * 0.09f)); p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            float m2 = s * 0.06f, arm = s * 0.30f;
            if (kind == FULL_EXIT) { m2 = s * 0.22f; arm = s * 0.24f; }
            float x0 = l + m2, y0 = t + m2, x1 = r - m2, y1 = b - m2;
            path.reset();
            path.moveTo(x0, y0 + arm); path.lineTo(x0, y0); path.lineTo(x0 + arm, y0);
            path.moveTo(x1 - arm, y0); path.lineTo(x1, y0); path.lineTo(x1, y0 + arm);
            path.moveTo(x0, y1 - arm); path.lineTo(x0, y1); path.lineTo(x0 + arm, y1);
            path.moveTo(x1 - arm, y1); path.lineTo(x1, y1); path.lineTo(x1, y1 - arm);
            cv.drawPath(path, p);
        } else {
            star(cx, cy, s * 0.5f, s * 0.22f);
            if (kind == STAR_ON) { p.setStyle(Paint.Style.FILL); cv.drawPath(path, p); }
            else {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(dp(1.5f), s * 0.08f));
                p.setStrokeJoin(Paint.Join.ROUND); cv.drawPath(path, p);
            }
        }
    }

    void star(float cx, float cy, float ro, float ri) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            float rad = (i % 2 == 0) ? ro : ri;
            float x = (float) (cx + rad * Math.cos(ang)), y = (float) (cy + rad * Math.sin(ang));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }
}
