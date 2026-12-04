package com.elgonady.ayahwall;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.*;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Random;

public class Renderer {
    static final int[][] PALETTES = {
        {0xFF0B3D2E, 0xFF145A43}, {0xFF1B2A49, 0xFF2F4B7C}, {0xFF3B1F3F, 0xFF5E3366},
        {0xFF402218, 0xFF6B3B27}, {0xFF0F3B4A, 0xFF1D6A7D}, {0xFF1E1E1E, 0xFF3A3A3A}
    };

    public static JSONObject randomAyah(Context c) throws Exception {
        AssetManager am = c.getAssets();
        InputStream in = am.open("ayat.json");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        JSONArray arr = new JSONArray(bo.toString("UTF-8"));
        return arr.getJSONObject(new Random().nextInt(arr.length()));
    }

    public static Bitmap render(Context c, int w, int h) throws Exception {
        JSONObject a = randomAyah(c);
        int[] pal = PALETTES[new Random().nextInt(PALETTES.length)];
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint bg = new Paint();
        bg.setShader(new LinearGradient(0, 0, w, h, pal[0], pal[1], Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, bg);
        // soft decorative circles
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE); ring.setColor(0x22FFFFFF); ring.setStrokeWidth(w * 0.004f);
        for (int i = 1; i <= 6; i++) cv.drawCircle(w / 2f, h * 0.42f, w * 0.12f * i, ring);

        Typeface tf = Typeface.createFromAsset(c.getAssets(), "fonts/naskh.ttf");
        String text = a.getString("t");
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(tf); tp.setColor(Color.WHITE);
        int boxW = (int) (w * 0.82f);
        float size = w * 0.075f;
        StaticLayout lay;
        while (true) {
            tp.setTextSize(size);
            lay = StaticLayout.Builder.obtain(text, 0, text.length(), tp, boxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.35f).build();
            if (lay.getHeight() <= h * 0.38f || size < w * 0.03f) break;
            size *= 0.92f;
        }
        float top = h * 0.30f;
        cv.save(); cv.translate((w - boxW) / 2f, top); lay.draw(cv); cv.restore();

        TextPaint rp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        rp.setTypeface(tf); rp.setColor(0xFFE8D9A8); rp.setTextSize(w * 0.045f); rp.setTextAlign(Paint.Align.CENTER);
        String ref = "﴾ سورة " + a.getString("s") + " - آية " + a.getInt("a") + " ﴿";
        cv.drawText(ref, w / 2f, top + lay.getHeight() + w * 0.1f, rp);
        return bmp;
    }
}
