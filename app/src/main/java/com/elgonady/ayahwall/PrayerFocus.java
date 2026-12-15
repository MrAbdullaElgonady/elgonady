package com.elgonady.ayahwall;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «وضع الصلاة»: شاشة هادية بتفضل مفتوحة والشاشة منوّرة لحد ما المستخدم يسجّل الصلاة
 * أو يوقفها بنفسه. مفيش قفل لتطبيقات تانية على أندرويد من غير صلاحية إتاحة (Accessibility)،
 * وده مقصود: التطبيق مش بيطلب صلاحية زي دي.
 */
public class PrayerFocus {

    static Dialog current;

    public static boolean isOpen() { return current != null; }

    public static void open(final MainActivity a, final int prayer) {
        close();
        final Dialog d = new Dialog(a);
        current = d;
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(a.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int pad = a.dp(24);
        root.setPadding(pad, a.dp(56), pad, pad);

        root.addView(a.text("وضع الصلاة", 14, a.SUB, false));
        TextView name = a.text(PPrefs.PRAYERS[prayer], 40, a.TXT, true);
        name.setPadding(0, a.dp(6), 0, 0);
        root.addView(name);
        final TextView timer = a.text("0:00", 60, a.ACC, true);
        timer.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
        timer.setPadding(0, a.dp(26), 0, 0);
        root.addView(timer);
        TextView hint = a.text("سيب الموبايل. الدنيا هادية لحد ما تخلص.", 14, a.SUB, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, a.dp(16), 0, 0);
        root.addView(hint);

        root.addView(new View(a), new LinearLayout.LayoutParams(-1, 0, 1f));

        android.widget.Button log = a.button("سجّل الصلاة", true);
        log.setOnClickListener(v -> {
            SalahLog.set(a, SalahStats.today(), prayer, 1);
            close();
            a.showTab(10);
        });
        root.addView(log, new LinearLayout.LayoutParams(-1, a.dp(52)));

        android.widget.Button stop = a.button("إيقاف وضع الصلاة", false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, a.dp(52));
        slp.topMargin = a.dp(10);
        stop.setOnClickListener(v -> close());
        root.addView(stop, slp);

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(a.BG));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        d.setCanceledOnTouchOutside(false);

        final long start = System.currentTimeMillis();
        final Handler h = new Handler(Looper.getMainLooper());
        h.post(new Runnable() {
            @Override public void run() {
                if (current != d) return;
                long s = (System.currentTimeMillis() - start) / 1000;
                timer.setText(String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60));
                h.postDelayed(this, 1000);
            }
        });
        d.show();
    }

    static void close() {
        if (current != null) {
            try { current.dismiss(); } catch (Throwable ignored) { }
            current = null;
        }
    }
}
