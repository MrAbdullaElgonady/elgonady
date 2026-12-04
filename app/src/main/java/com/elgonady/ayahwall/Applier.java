package com.elgonady.ayahwall;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.DisplayMetrics;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Applier {
    static final Random RND = new Random();

    public static Renderer.Content content(Context c) {
        int src = Prefs.source(c);
        if (src == 2) {
            String t = Prefs.customText(c).trim();
            if (!t.isEmpty()) return new Renderer.Content(t, "", null);
        }
        List<Ayat.A> list;
        if (src == 1) {
            list = new ArrayList<>();
            for (String k : Prefs.favorites(c)) { Ayat.A a = Ayat.find(c, k); if (a != null) list.add(a); }
            if (list.isEmpty()) list = Ayat.byCategory(c, Prefs.category(c));
        } else list = Ayat.byCategory(c, Prefs.category(c));
        return of(list.get(RND.nextInt(list.size())));
    }

    public static Renderer.Content of(Ayat.A a) { return new Renderer.Content(a.t, a.ref(), a); }

    public static Themes.T theme(Context c) {
        if (Prefs.photoOn(c) && Renderer.photoFile(c).exists()) return Themes.PHOTO_THEME;
        int t = Prefs.theme(c);
        if (t == -2) t = Themes.byHour();
        if (t < 0 || t >= Themes.ALL.length) t = RND.nextInt(Themes.ALL.length);
        return Themes.ALL[t];
    }

    public static Bitmap build(Context c, Renderer.Content ct) throws Exception {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return Renderer.render(c, dm.widthPixels, dm.heightPixels, theme(c), ct == null ? content(c) : ct, RND.nextLong());
    }

    public static synchronized void set(Context c, Bitmap b) throws Exception {
        int flags;
        switch (Prefs.target(c)) {
            case 0: flags = WallpaperManager.FLAG_SYSTEM; break;
            case 1: flags = WallpaperManager.FLAG_LOCK; break;
            default: flags = WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK;
        }
        WallpaperManager.getInstance(c).setBitmap(b, null, true, flags);
        Prefs.setLast(c, System.currentTimeMillis());
    }

    public static void apply(Context c) throws Exception { apply(c, null); }

    public static void apply(Context c, Renderer.Content ct) throws Exception {
        Bitmap b = build(c, ct);
        set(c, b);
        b.recycle();
    }

    /** Background triggers (WorkManager + alarm both fire): skip if a change happened recently. */
    public static synchronized void applyIfDue(Context c) throws Exception {
        long gap = Prefs.MINUTES[Prefs.interval(c)] * 60_000L * 8 / 10;
        if (System.currentTimeMillis() - Prefs.last(c) < gap) return;
        apply(c);
    }
}
