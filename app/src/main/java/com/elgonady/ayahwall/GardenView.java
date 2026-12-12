package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * حديقة الحسنات: نبتة واحدة بتكبر مع أيام اللي بتتحسب في السلسلة.
 * ٦ مراحل: بذرة، نبتة، فروع، أوراق، وردة، شجرة كاملة. مفيش أي لوم لو رجعت لبذرة.
 */
public class GardenView extends View {
    final int acc, gold, pot, soil;
    int streak;

    public GardenView(Context c, int acc, int gold, int pot, int soil, int streak) {
        super(c);
        this.acc = acc; this.gold = gold; this.pot = pot; this.soil = soil; this.streak = streak;
    }

    void setStreak(int s) { streak = s; invalidate(); }

    static int stage(int streak) {
        if (streak <= 0) return 0;
        if (streak <= 2) return 1;
        if (streak <= 4) return 2;
        if (streak <= 6) return 3;
        if (streak <= 9) return 4;
        return 5;
    }

    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        float cx = w / 2f, groundY = h * 0.84f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float d = getResources().getDisplayMetrics().density;
        int st = stage(streak);

        // الأصيص
        p.setColor(pot); p.setStyle(Paint.Style.FILL);
        Path potP = new Path();
        float pw = Math.min(w * 0.42f, 120 * d), ph = h * 0.16f;
        potP.moveTo(cx - pw / 2, groundY);
        potP.lineTo(cx + pw / 2, groundY);
        potP.lineTo(cx + pw * 0.34f, groundY + ph);
        potP.lineTo(cx - pw * 0.34f, groundY + ph);
        potP.close();
        cv.drawPath(potP, p);

        if (st == 0) {
            p.setColor(soil);
            cv.drawCircle(cx, groundY - 4 * d, 5 * d, p);
            return;
        }

        float[] heights = {0, 0.26f, 0.42f, 0.58f, 0.70f, 0.74f};
        float stemH = h * heights[st];
        p.setColor(acc); p.setStrokeWidth(5 * d); p.setStrokeCap(Paint.Cap.ROUND);
        cv.drawLine(cx, groundY, cx, groundY - stemH, p);

        // الأوراق
        int leaves = Math.min(st + 1, 5);
        for (int i = 0; i < leaves; i++) {
            float f = 0.55f + i * 0.14f;
            float y = groundY - stemH * f;
            int dir = (i % 2 == 0) ? -1 : 1;
            Path leaf = new Path();
            leaf.moveTo(cx, y);
            leaf.quadTo(cx + dir * 26 * d, y - 14 * d, cx + dir * 32 * d, y + 2 * d);
            leaf.quadTo(cx + dir * 18 * d, y + 12 * d, cx, y);
            p.setColor(acc);
            p.setAlpha(140 + i * 22);
            cv.drawPath(leaf, p);
            p.setAlpha(255);
        }

        if (st >= 5) {
            p.setColor(gold);
            cv.drawCircle(cx, groundY - stemH - 8 * d, 9 * d, p);
            p.setColor(0x99FFFFFF);
            cv.drawCircle(cx - 2 * d, groundY - stemH - 10 * d, 3 * d, p);
        }
        // خط الأرض
        p.setColor(soil); p.setStrokeWidth(2 * d);
        cv.drawLine(cx - pw * 0.6f, groundY, cx + pw * 0.6f, groundY, p);
    }
}
