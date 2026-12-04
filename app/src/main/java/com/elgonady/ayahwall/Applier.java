package com.elgonady.ayahwall;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.DisplayMetrics;
import java.util.Random;

public class Applier {
    /** Used by background triggers: skips if a change already happened recently (WorkManager and alarm both fire). */
    public static synchronized void applyIfDue(Context c) throws Exception {
        long gap = Prefs.MINUTES[Prefs.interval(c)] * 60_000L * 8 / 10;
        if (System.currentTimeMillis() - Prefs.last(c) < gap) return;
        apply(c);
    }

    public static synchronized void apply(Context c) throws Exception {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int t = Prefs.theme(c);
        if (t < 0 || t >= Themes.ALL.length) t = new Random().nextInt(Themes.ALL.length);
        Bitmap b = Renderer.render(c, dm.widthPixels, dm.heightPixels, Themes.ALL[t], Renderer.randomAyah(c), new Random().nextLong());
        int flags;
        switch (Prefs.target(c)) {
            case 0: flags = WallpaperManager.FLAG_SYSTEM; break;
            case 1: flags = WallpaperManager.FLAG_LOCK; break;
            default: flags = WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK;
        }
        WallpaperManager.getInstance(c).setBitmap(b, null, true, flags);
        b.recycle();
        Prefs.setLast(c, System.currentTimeMillis());
    }
}
