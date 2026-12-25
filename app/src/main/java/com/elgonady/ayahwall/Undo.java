package com.elgonady.ayahwall;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شريط «اتشالت — رجّعها» أسفل الشاشة.
 *
 * قاعدة التطبيق: أي حذف (علامة أو آية مفضلة) بيتم فوراً بس بيقعد قابل للتراجع ٥ ثواني،
 * عشان ضغطة غلط ما تضيّعش حاجة. نفس الشكل في المصحف وفي المفضلة.
 */
public class Undo {

    static final int LIFE_MS = 5000;
    static View shown;
    static Runnable pending;
    static final Handler H = new Handler(Looper.getMainLooper());
    static final Runnable EXPIRE = () -> { pending = null; hide(); };

    /** يعرض الشريط في أي حاوية (FrameLayout أو LinearLayout). */
    public static void show(Activity a, ViewGroup host, String msg, Runnable undo) {
        if (a == null || host == null || a.isFinishing()) return;
        hide();
        pending = undo;

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setPadding(dp(a, 14), 0, dp(a, 10), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0A1B15);
        bg.setCornerRadius(dp(a, 14));
        bg.setStroke(dp(a, 1), 0x33FFFFFF);
        bar.setBackground(bg);
        bar.setElevation(dp(a, 12));
        bar.setAlpha(0f);

        TextView t = new TextView(a);
        t.setText(msg);
        t.setTextSize(13);
        t.setTextColor(0xFFEAF6F0);
        t.setTypeface(Fonts.get(a, 0), Typeface.NORMAL);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView act = new TextView(a);
        act.setText("رجّعها");
        act.setTextSize(13.5f);
        act.setTextColor(0xFF8FE7C0);
        act.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        act.setGravity(Gravity.CENTER);
        act.setPadding(dp(a, 12), dp(a, 8), dp(a, 6), dp(a, 8));
        bar.addView(act);

        ViewGroup.LayoutParams lp;
        if (host instanceof FrameLayout) {
            FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(-1, dp(a, 48));
            f.gravity = Gravity.BOTTOM;
            f.setMargins(dp(a, 14), 0, dp(a, 14), dp(a, 16));
            lp = f;
        } else {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, dp(a, 48));
            l.setMargins(dp(a, 14), 0, dp(a, 14), dp(a, 16));
            lp = l;
        }
        host.addView(bar, lp);
        shown = bar;
        bar.animate().alpha(1f).setDuration(160).start();
        H.removeCallbacks(EXPIRE);
        H.postDelayed(EXPIRE, LIFE_MS);

        act.setOnClickListener(v -> {
            Runnable r = pending;
            pending = null;
            hide();
            if (r != null) r.run();
        });
    }

    public static void hide() {
        H.removeCallbacks(EXPIRE);
        final View v = shown;
        shown = null;
        if (v == null) return;
        v.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        }).start();
    }

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }
}
