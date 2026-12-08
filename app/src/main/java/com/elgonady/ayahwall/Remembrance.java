package com.elgonady.ayahwall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.app.NotificationCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A short remembrance right after unlock: small overlay card, or a quiet heads-up notification when the overlay isn't allowed. */
public class Remembrance {
    public static final String[] TYPES = {"صلاة على النبي ﷺ", "آية", "حديث", "ذكر", "بسملة"};
    public static final String BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ";
    static final Random RND = new Random();
    static View current; static final Handler H = new Handler(Looper.getMainLooper());
    static List<String[]> salawat, hadith;

    public static class Item { public String title, text, src; }

    static synchronized void load(Context c) {
        if (salawat != null) return;
        salawat = new ArrayList<>(); hadith = new ArrayList<>();
        try {
            JSONObject o = new JSONObject(Ayat.read(c, "remember.json"));
            JSONArray s = o.getJSONArray("salawat"), h = o.getJSONArray("hadith");
            for (int i = 0; i < s.length(); i++) salawat.add(new String[]{s.getJSONObject(i).getString("t"), s.getJSONObject(i).getString("s")});
            for (int i = 0; i < h.length(); i++) hadith.add(new String[]{h.getJSONObject(i).getString("t"), h.getJSONObject(i).getString("s")});
        } catch (Exception ignored) { }
    }

    /** Floating card: an ayah, dhikr, hadith or basmala. Salawat text only if nothing else is switched on. Never empty. */
    public static Item pickCard(Context c) {
        load(c);
        int mask = Prefs.rTypes(c);
        List<Integer> on = new ArrayList<>();
        for (int i = 1; i < TYPES.length; i++) if ((mask & (1 << i)) != 0) on.add(i);
        if (on.isEmpty()) on.add(0);
        Item it = pickType(c, on.get(RND.nextInt(on.size())));
        return it != null ? it : pickType(c, 4);
    }

    public static Item pick(Context c) {
        load(c);
        int mask = Prefs.rTypes(c);
        List<Integer> on = new ArrayList<>();
        for (int i = 0; i < TYPES.length; i++) if ((mask & (1 << i)) != 0) on.add(i);
        if (on.isEmpty()) return null;
        return pickType(c, on.get(RND.nextInt(on.size())));
    }

    /** type index into TYPES: 0 salawat, 1 ayah, 2 hadith, 3 dhikr, 4 basmala */
    public static Item pickType(Context c, int type) {
        load(c);
        Item it = new Item(); it.title = TYPES[type];
        switch (type) {
            case 0: { if (salawat.isEmpty()) return null; String[] s = salawat.get(RND.nextInt(salawat.size())); it.text = s[0]; it.src = s[1]; break; }
            case 1: {
                List<Ayat.A> all = Ayat.all(c), sh = new ArrayList<>();
                for (Ayat.A a : all) if (a.t.length() <= 200) sh.add(a);
                if (sh.isEmpty()) return null;
                Ayat.A a = sh.get(RND.nextInt(sh.size())); it.text = a.t; it.src = a.ref(); break;
            }
            case 2: { if (hadith.isEmpty()) return null; String[] s = hadith.get(RND.nextInt(hadith.size())); it.text = s[0]; it.src = s[1]; break; }
            case 3: { Adhkar.D d = Adhkar.shortOne(c); it.text = d.t + (d.n > 1 ? "  (" + d.n + " مرة)" : ""); it.src = "حصن المسلم"; break; }
            default: it.text = BASMALA; it.src = "سورة الفاتحة • آية 1";
        }
        return it;
    }

    /** Called on ACTION_USER_PRESENT. Respects on/off, frequency and types. */
    public static void maybeShow(final Context c) { show(c, false); }

    /** force = periodic repeat while the phone is in use (ignores the unlock frequency gap). */
    public static void show(final Context c, boolean force) {
        if (!Prefs.rOn(c)) return;
        long gap = Prefs.R_GAP_MIN[Prefs.rGap(c)] * 60_000L;
        long now = System.currentTimeMillis();
        if (!force && gap > 0 && now - Prefs.rLast(c) < gap) return;
        Item it0 = pickCard(c);
        if (it0 == null) it0 = pickType(c, 4);
        final Item it = it0;
        Prefs.setRLast(c, now);
        H.post(() -> { if (!showOverlay(c, it)) notifyQuiet(c, it); });
        Speaker.speak(c); // the voice is always the salawat clip, separate from the card text
    }

    public static boolean canOverlay(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f); }

    static int statusBar(Context c) {
        try {
            int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) return c.getResources().getDimensionPixelSize(id);
        } catch (Throwable ignored) { }
        return dp(c, 24);
    }

    public static boolean showOverlay(final Context c, Item it) {
        if (!canOverlay(c)) return false;
        try {
            final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
            dismiss(c);
            boolean dark = (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL); card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            card.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 16));
            GradientDrawable g = new GradientDrawable(); g.setColor(dark ? 0xF21B231A : 0xF2F8F7F0); g.setCornerRadius(dp(c, 24));
            g.setStroke(dp(c, 1), dark ? 0xFF33402F : 0xFFD6D8C6);
            card.setBackground(g); card.setElevation(dp(c, 8));
            int txt = dark ? 0xFFE9EFE4 : 0xFF1F2B1B, sub = dark ? 0xFFA9B8A2 : 0xFF64715C, acc = dark ? 0xFFA9C58F : 0xFF4F6F3A;
            TextView t1 = new TextView(c); t1.setText(it.title); t1.setTextColor(acc); t1.setTextSize(12); t1.setTypeface(Fonts.get(c, 0), Typeface.BOLD);
            TextView t2 = new TextView(c); t2.setText(it.text); t2.setTextColor(txt); t2.setTextSize(it.text.length() > 140 ? 15 : 18); t2.setTypeface(Fonts.get(c, 0));
            t2.setLineSpacing(0, 1.35f); t2.setPadding(0, dp(c, 8), 0, dp(c, 8)); t2.setMaxLines(9);
            TextView t3 = new TextView(c); t3.setText(it.src); t3.setTextColor(sub); t3.setTextSize(11); t3.setTypeface(Fonts.get(c, 0));
            card.addView(t1); card.addView(t2); card.addView(t3);
            // 16dp side margins inside a padded wrapper: the window itself is never wider than the screen
            android.widget.FrameLayout wrap = new android.widget.FrameLayout(c);
            wrap.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            int side = dp(c, 16);
            wrap.setPadding(side, dp(c, 10), side, dp(c, 10));
            wrap.addView(card, new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));

            int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP; lp.y = statusBar(c) + dp(c, 10); lp.x = 0;
            if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            wrap.setAlpha(0f); wrap.setTranslationY(-dp(c, 20));
            wrap.setOnClickListener(v -> dismiss(c));
            wm.addView(wrap, lp); current = wrap;
            wrap.animate().alpha(1f).translationY(0).setDuration(260).start();
            int secs = Prefs.R_SECS[Prefs.rSecs(c)];
            final View mine = wrap;
            H.postDelayed(() -> { if (current == mine) dismiss(c); }, secs * 1000L);
            return true;
        } catch (Throwable e) { current = null; return false; }
    }

    public static void dismiss(final Context c) {
        final View v = current; current = null;
        if (v == null) return;
        try {
            v.animate().alpha(0f).setDuration(200).withEndAction(() -> {
                try { ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).removeView(v); } catch (Throwable ignored) { }
            }).start();
        } catch (Throwable e) { try { ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).removeView(v); } catch (Throwable ignored) { } }
    }

    public static void notifyQuiet(Context c, Item it) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("remember", "نور · تذكرة عند فتح الموبايل", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null); ch.enableVibration(false); ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent tap = PendingIntent.getActivity(c, 70, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(c, "remember").setSmallIcon(R.drawable.ic_nur_notify).setColor(0xFF3A5428)
            .setContentTitle(it.title).setContentText(it.text).setSubText(it.src)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(it.text))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setSilent(true).setAutoCancel(true).setTimeoutAfter(Prefs.R_SECS[Prefs.rSecs(c)] * 1000L + 4000).setContentIntent(tap).build();
        try { nm.notify(71, n); } catch (SecurityException ignored) { }
    }
}
