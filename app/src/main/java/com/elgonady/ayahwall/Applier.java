package com.elgonady.ayahwall;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.DisplayMetrics;

public class Applier {
    public static void apply(Context c) throws Exception {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        Bitmap b = Renderer.render(c, dm.widthPixels, dm.heightPixels);
        WallpaperManager.getInstance(c).setBitmap(b, null, true, WallpaperManager.FLAG_LOCK);
        b.recycle();
    }
}
