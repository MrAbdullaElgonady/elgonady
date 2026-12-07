package com.elgonady.ayahwall;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;

/**
 * "شارك كصورة": renders the ayah with the current theme and font, adds a quiet
 * "نور الجنيدي" line in its own strip at the bottom (so it never sits on the
 * ayah or the reference), then hands it to the normal share sheet.
 */
public class ShareAyah {

    static final int W = 1080;
    static final int BODY_H = 1260;
    static final int BAND_H = 116;

    public static void share(final Activity a, final Ayat.A ayah) {
        if (ayah == null) return;
        Toast.makeText(a, "بنجهّز الصورة...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String error = null;
            try {
                final File file = render(a, ayah);
                final Uri uri = FileProvider.getUriForFile(a, "com.elgonady.ayahwall.files", file);
                a.runOnUiThread(() -> {
                    try {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("image/png");
                        send.putExtra(Intent.EXTRA_STREAM, uri);
                        send.putExtra(Intent.EXTRA_TEXT, ayah.ref());
                        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        a.startActivity(Intent.createChooser(send, "شارك الآية"));
                    } catch (Throwable t) {
                        Toast.makeText(a, "مش لاقي تطبيق يشارك", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Throwable t) {
                error = t.getMessage();
            }
            if (error != null) {
                final String m = error;
                a.runOnUiThread(() -> Toast.makeText(a, "مش قادر أجهّز الصورة: " + m, Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    /** The image itself: themed ayah on top, a signature strip underneath. */
    public static File render(Activity a, Ayat.A ayah) throws Exception {
        int themeIdx = Prefs.theme(a);
        if (themeIdx < 0 || themeIdx >= Themes.ALL.length) themeIdx = Themes.ALL.length - 1;
        Themes.T th = Themes.ALL[themeIdx];

        Bitmap body = Renderer.render(a, W, BODY_H, th, new Renderer.Content(ayah.t, ayah.ref(), ayah), System.currentTimeMillis());

        Bitmap out = Bitmap.createBitmap(W, BODY_H + BAND_H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawBitmap(body, 0, 0, null);

        Paint band = new Paint();
        band.setColor(th.bottom);
        cv.drawRect(0, BODY_H, W, BODY_H + BAND_H, band);

        Paint line = new Paint();
        line.setColor(th.accent);
        line.setAlpha(70);
        cv.drawRect(0, BODY_H, W, BODY_H + 2, line);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Fonts.get(a, 0));
        p.setTextSize(38);
        p.setColor(th.ref);
        p.setTextAlign(Paint.Align.CENTER);
        cv.drawText("نور الجنيدي", W / 2f, BODY_H + BAND_H * 0.64f, p);

        File dir = new File(a.getCacheDir(), "shares");
        if (!dir.exists()) dir.mkdirs();
        File file = new File(dir, "ayah-" + ayah.n + "-" + ayah.a + ".png");
        FileOutputStream fos = new FileOutputStream(file);
        out.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        out.recycle();
        body.recycle();
        return file;
    }
}
