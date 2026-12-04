package com.elgonady.ayahwall;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.DisplayMetrics;
import java.util.Random;

public class Applier {
    public static void apply(Context c) throws Exception {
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
    }
}
