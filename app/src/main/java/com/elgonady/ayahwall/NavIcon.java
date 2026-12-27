package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * أيقونات التنقل — كلها مرسومة بالكود على شبكة 24×24 زي أيقونات نسخة الويب،
 * من غير صور ولا خطوط ولا أي أصول جديدة. نفس أسلوب {@link Glyph}.
 */
public class NavIcon extends View {
    public static final int HOME = 0, QURAN = 1, AYAT = 2, KHATMA = 3, ADHKAR = 4, TASBEEH = 5,
        SALAWAT = 6, PRAYER = 7, SALAHI = 8, WALL = 9, ABOUT = 10, SUPPORT = 11, SEARCH = 12,
        HADITH = 13, TASKS = 14, CLOSE = 15, BACK = 16, CHECK = 17,
        QUARTERS = 18, FONT_BIG = 19, FONT_SMALL = 20, THEME = 21;

    final int kind;
    int color;
    int boxDp;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();

    public NavIcon(Context c, int kind, int color, int boxDp) {
        super(c);
        this.kind = kind;
        this.color = color;
        this.boxDp = boxDp;
        setWillNotDraw(false);
    }

    public NavIcon(Context c, int kind, int color) { this(c, kind, color, 19); }

    public void setIconColor(int c) { color = c; invalidate(); }

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int size = dp(boxDp);
        setMeasuredDimension(resolveSize(size, wSpec), resolveSize(size, hSpec));
    }

    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        float s = Math.min(w, h);
        if (s <= 0) return;
        float k = s / 24f;
        cv.save();
        cv.translate((w - s) / 2f, (h - s) / 2f);
        cv.scale(k, k);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.7f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        pf.setColor(color);
        pf.setStyle(Paint.Style.FILL);
        path.reset();

        switch (kind) {
            case HOME:
                path.moveTo(4, 11); path.lineTo(12, 4); path.lineTo(20, 11);
                path.lineTo(20, 19.5f); path.lineTo(4, 19.5f); path.close();
                break;
            case QURAN:
                path.moveTo(12, 6.6f);
                path.cubicTo(10.2f, 5.3f, 8, 4.7f, 5.5f, 4.7f);
                path.lineTo(5.5f, 17.1f);
                path.cubicTo(8, 17.1f, 10.2f, 17.7f, 12, 19);
                path.cubicTo(13.8f, 17.7f, 16, 17.1f, 18.5f, 17.1f);
                path.lineTo(18.5f, 4.7f);
                path.cubicTo(16, 4.7f, 13.8f, 5.3f, 12, 6.6f);
                path.close();
                path.moveTo(12, 6.6f); path.lineTo(12, 19);
                break;
            case AYAT:
                path.moveTo(5, 4.5f); path.lineTo(14.5f, 4.5f); path.lineTo(19, 9);
                path.lineTo(19, 19.5f); path.lineTo(5, 19.5f); path.close();
                path.moveTo(8.5f, 12); path.lineTo(15.5f, 12);
                path.moveTo(8.5f, 15.5f); path.lineTo(13, 15.5f);
                break;
            case KHATMA:
                path.addCircle(12, 12, 8.5f, Path.Direction.CW);
                path.moveTo(12, 7.5f); path.lineTo(12, 12); path.lineTo(15, 14);
                break;
            case ADHKAR:
                path.moveTo(12, 3.5f);
                path.cubicTo(12, 3.5f, 17, 9, 17, 13);
                path.cubicTo(17, 15.8f, 14.8f, 18, 12, 18);
                path.cubicTo(9.2f, 18, 7, 15.8f, 7, 13);
                path.cubicTo(7, 9, 12, 3.5f, 12, 3.5f);
                path.close();
                break;
            case TASBEEH:
                path.addCircle(12, 12, 8.5f, Path.Direction.CW);
                path.addCircle(12, 12, 2.8f, Path.Direction.CW);
                break;
            case SALAWAT:
                star(12, 12.2f, 8.6f, 3.7f);
                break;
            case PRAYER:
                path.moveTo(4, 17); path.lineTo(20, 17);
                path.moveTo(7, 17); path.cubicTo(7, 12.4f, 17, 12.4f, 17, 17);
                path.moveTo(12, 4); path.lineTo(12, 7.5f);
                break;
            case SALAHI:
                path.moveTo(4, 7); path.lineTo(20, 7);
                path.moveTo(4, 12); path.lineTo(20, 12);
                path.moveTo(4, 17); path.lineTo(14, 17);
                break;
            case WALL:
                path.moveTo(4, 5.5f); path.lineTo(20, 5.5f); path.lineTo(20, 18.5f);
                path.lineTo(4, 18.5f); path.close();
                path.moveTo(4, 15); path.lineTo(8.5f, 11); path.lineTo(12.5f, 14.5f);
                path.lineTo(15.5f, 12); path.lineTo(19.5f, 15);
                break;
            case ABOUT:
                path.addCircle(12, 12, 8.5f, Path.Direction.CW);
                path.moveTo(12, 10.6f); path.lineTo(12, 16.6f);
                break;
            case SUPPORT:
                path.moveTo(12, 19.6f);
                path.cubicTo(11.2f, 18.9f, 5, 15.3f, 5, 10.9f);
                path.cubicTo(5, 8.8f, 6.7f, 7.1f, 8.8f, 7.1f);
                path.cubicTo(10.3f, 7.1f, 11.4f, 8f, 12, 9.3f);
                path.cubicTo(12.6f, 8f, 13.7f, 7.1f, 15.2f, 7.1f);
                path.cubicTo(17.3f, 7.1f, 19, 8.8f, 19, 10.9f);
                path.cubicTo(19, 15.3f, 12.8f, 18.9f, 12, 19.6f);
                path.close();
                break;
            case SEARCH:
                path.addCircle(11, 11, 7, Path.Direction.CW);
                path.moveTo(20, 20); path.lineTo(15.8f, 15.8f);
                break;
            case HADITH:
                path.moveTo(6.2f, 4.5f); path.lineTo(17.5f, 4.5f);
                path.cubicTo(18.3f, 4.5f, 19, 5.2f, 19, 6);
                path.lineTo(19, 19.5f); path.lineTo(7.7f, 19.5f);
                path.cubicTo(6.9f, 19.5f, 6.2f, 18.8f, 6.2f, 18);
                path.close();
                path.moveTo(6.2f, 18); path.cubicTo(6.2f, 17.2f, 6.9f, 16.5f, 7.7f, 16.5f);
                path.lineTo(19, 16.5f);
                path.moveTo(10, 8.4f); path.lineTo(16, 8.4f);
                path.moveTo(10, 11.4f); path.lineTo(14.2f, 11.4f);
                break;
            case TASKS:
                path.moveTo(6, 7); path.lineTo(18, 7);
                path.moveTo(6, 12); path.lineTo(18, 12);
                path.moveTo(6, 17); path.lineTo(12.5f, 17);
                path.moveTo(15, 17); path.lineTo(16.8f, 18.8f); path.lineTo(20, 15.4f);
                break;
            case CLOSE:
                path.moveTo(6.5f, 6.5f); path.lineTo(17.5f, 17.5f);
                path.moveTo(17.5f, 6.5f); path.lineTo(6.5f, 17.5f);
                break;
            case BACK:
                path.moveTo(14.5f, 5.5f); path.lineTo(8.5f, 12); path.lineTo(14.5f, 18.5f);
                break;
            case CHECK:
                path.moveTo(5, 12.5f); path.lineTo(9.6f, 17); path.lineTo(19, 6.5f);
                break;
            case QUARTERS:
                path.addRect(4, 4, 11, 11, Path.Direction.CW);
                path.addRect(13, 4, 20, 11, Path.Direction.CW);
                path.addRect(4, 13, 11, 20, Path.Direction.CW);
                path.addRect(13, 13, 20, 20, Path.Direction.CW);
                break;
            case FONT_BIG:
            case FONT_SMALL:
                // حرف A كبير + علامة + أو − في الركن = حجم الخط
                path.moveTo(5.5f, 17); path.lineTo(9.6f, 6); path.lineTo(13.7f, 17);
                path.moveTo(7.2f, 13.2f); path.lineTo(12, 13.2f);
                if (kind == FONT_BIG) {
                    path.moveTo(18, 14.5f); path.lineTo(18, 20.5f);
                    path.moveTo(15, 17.5f); path.lineTo(21, 17.5f);
                } else {
                    path.moveTo(15, 17.5f); path.lineTo(21, 17.5f);
                }
                break;
            case THEME:
                path.addCircle(12, 12, 4.2f, Path.Direction.CW);
                path.moveTo(12, 3.2f); path.lineTo(12, 5.4f);
                path.moveTo(12, 18.6f); path.lineTo(12, 20.8f);
                path.moveTo(3.2f, 12); path.lineTo(5.4f, 12);
                path.moveTo(18.6f, 12); path.lineTo(20.8f, 12);
                path.moveTo(5.9f, 5.9f); path.lineTo(7.4f, 7.4f);
                path.moveTo(16.6f, 16.6f); path.lineTo(18.1f, 18.1f);
                path.moveTo(18.1f, 5.9f); path.lineTo(16.6f, 7.4f);
                path.moveTo(7.4f, 16.6f); path.lineTo(5.9f, 18.1f);
                break;
            default:
                path.moveTo(4, 12); path.lineTo(20, 12);
                break;
        }
        cv.drawPath(path, p);
        if (kind == ABOUT) cv.drawCircle(12, 7.7f, 0.95f, pf);
        cv.restore();
    }

    void star(float cx, float cy, float ro, float ri) {
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            float rad = (i % 2 == 0) ? ro : ri;
            float x = (float) (cx + rad * Math.cos(ang)), y = (float) (cy + rad * Math.sin(ang));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }
}
