package com.elgonady.ayahwall;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شريط المشغل في شاشة المصحف: تشغيل/إيقاف، الآية اللي بتتقال، السورة والقارئ،
 * السابق/التالي، شريط تقدم، إغلاق كامل، وفتح شيت الإعدادات.
 *
 * الشريط رفيع (٦٤dp) ومايغطيش نص الصفحة لأنه بيقعد تحت الصفحة مش فوقها.
 */
public class PlayerBar {

    public interface Cb { void onTick(); void onOpenSheet(); void onClose(); void onFollow(); }

    final Activity a;
    final Cb cb;
    final LinearLayout root;
    final FrameLayout track;
    final View fill;
    final TextView play, prev, next, ayah, meta, resume;

    final Handler H = new Handler(Looper.getMainLooper());
    Runnable ticker;
    boolean running;

    public PlayerBar(Activity a, Cb cb) {
        this.a = a;
        this.cb = cb;
        boolean dark = Prefs.dark(a);
        int ink = dark ? 0xFFEAF6F0 : 0xFF0F2A20;
        int sub = dark ? 0xFFA9C4B7 : 0xFF4B6B5E;
        int card = dark ? 0xFF0C1F18 : 0xFFFFFFFF;
        int line = dark ? 0xFF1C3A2C : 0xFFD3E9DF;

        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(card);
        bg.setStroke(dp(1), line);
        root.setBackground(bg);
        root.setElevation(dp(8));

        // شريط التقدم (خط رفيع فوق)
        track = new FrameLayout(a);
        track.setBackgroundColor(line);
        fill = new View(a);
        GradientDrawable fb = new GradientDrawable();
        fb.setColor(0xFF0B7A48);
        fill.setBackground(fb);
        track.addView(fill, new FrameLayout.LayoutParams(0, dp(3)));
        root.addView(track, new LinearLayout.LayoutParams(-1, dp(3)));

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(dp(10), dp(6), dp(10), dp(6));

        play = btn("▶", 20, 0xFF0B7A48, true);
        play.setOnClickListener(v -> QuranService.toggle(a));
        row.addView(play, new LinearLayout.LayoutParams(dp(40), dp(40)));

        prev = btn("⏮", 15, sub, false);
        prev.setOnClickListener(v -> QuranService.prev(a));
        row.addView(prev, new LinearLayout.LayoutParams(dp(34), dp(40)));

        next = btn("⏭", 15, sub, false);
        next.setOnClickListener(v -> QuranService.next(a));
        row.addView(next, new LinearLayout.LayoutParams(dp(34), dp(40)));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
        clp.setMarginStart(dp(8));
        clp.setMarginEnd(dp(6));

        ayah = new TextView(a);
        ayah.setTextSize(13);
        ayah.setTextColor(ink);
        ayah.setTypeface(Fonts.get(a, 0), Typeface.BOLD);
        ayah.setSingleLine(true);
        ayah.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(ayah);

        meta = new TextView(a);
        meta.setTextSize(10.5f);
        meta.setTextColor(sub);
        meta.setTypeface(Fonts.get(a, 0), Typeface.NORMAL);
        meta.setSingleLine(true);
        meta.setPadding(0, dp(2), 0, 0);
        col.addView(meta);
        row.addView(col, clp);

        resume = btn("ارجع للآية", 11, 0xFF06553A, true);
        resume.setBackground(round(0x1C0B7A48, 999));
        resume.setVisibility(View.GONE);
        resume.setOnClickListener(v -> cb.onFollow());
        row.addView(resume, new LinearLayout.LayoutParams(-2, dp(30)));

        TextView gear = btn("⚙", 16, sub, false);
        gear.setOnClickListener(v -> cb.onOpenSheet());
        row.addView(gear, new LinearLayout.LayoutParams(dp(34), dp(40)));

        TextView x = btn("✕", 15, sub, false);
        x.setOnClickListener(v -> cb.onClose());
        row.addView(x, new LinearLayout.LayoutParams(dp(34), dp(40)));

        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    public View view() { return root; }

    TextView btn(String s, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Fonts.get(a, 0), bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    int dp(float v) { return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f); }

    // ------------------------------------------------------------------ التحديث

    public void start() {
        if (running) return;
        running = true;
        ticker = new Runnable() {
            @Override public void run() {
                if (!running) return;
                cb.onTick();
                H.postDelayed(this, 500);
            }
        };
        H.post(ticker);
    }

    public void stop() {
        running = false;
        if (ticker != null) H.removeCallbacks(ticker);
    }

    /** يعكس حالة المشغل الحالية على الشريط. */
    public void refresh(boolean follow) {
        int at = QuranService.currentIndex();
        boolean active = QuranService.active() || QuranService.lastError != null;
        root.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) return;
        play.setText(QuranService.isPlaying() ? "⏸" : "▶");
        if (QuranService.lastError != null && !QuranService.isPlaying()) {
            ayah.setText(QuranService.lastError);
            meta.setText("نزّل السورة من ⚙ عشان تسمعها من غير نت");
        } else if (MushafData.all != null && at < MushafData.all.size()) {
            Ayat.A x = MushafData.all.get(at);
            String t = x.t == null ? "" : x.t.replace("\n", " ");
            ayah.setText(t.length() > 70 ? t.substring(0, 70) + "…" : t);
            meta.setText(QuranService.pausedByAdhan
                    ? "موقوف مؤقتاً · الأذان شغال"
                    : "سورة " + x.s + " · آية " + MushafData.ar(x.a) + " · "
                        + QuranAudio.RECITER_NAMES[QuranAudio.reciterName(Prefs.qReciter(a))]);
        }
        resume.setVisibility(follow ? View.GONE : View.VISIBLE);
        int dur = QuranService.duration(), pos = QuranService.position();
        int w = track.getWidth();
        int fw = dur > 0 ? (int) ((long) w * Math.min(pos, dur) / dur) : 0;
        fill.getLayoutParams().width = fw;
        fill.requestLayout();
    }
}
