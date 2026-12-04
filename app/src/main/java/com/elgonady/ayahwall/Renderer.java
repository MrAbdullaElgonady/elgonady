package com.elgonady.ayahwall;

import android.content.Context;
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
    static JSONArray cache;
    static Typeface font;

    public static synchronized JSONArray all(Context c) throws Exception {
        if (cache == null) {
            InputStream in = c.getAssets().open("ayat.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            cache = new JSONArray(bo.toString("UTF-8"));
        }
        return cache;
    }

    public static JSONObject randomAyah(Context c) throws Exception {
        JSONArray a = all(c);
        return a.getJSONObject(new Random().nextInt(a.length()));
    }

    public static synchronized Typeface font(Context c) {
        if (font == null) font = Typeface.createFromAsset(c.getAssets(), "fonts/naskh.ttf");
        return font;
    }

    static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    public static Bitmap render(Context c, int w, int h, Themes.T th, JSONObject ayah, long seed) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Random r = new Random(seed);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, th.top, th.bottom, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        p.setShader(null);
        decorate(cv, w, h, th, r, p);
        drawText(c, cv, w, h, th, ayah);
        return bmp;
    }

    static void decorate(Canvas cv, int w, int h, Themes.T th, Random r, Paint p) {
        p.setStyle(Paint.Style.FILL);
        switch (th.style) {
            case Themes.STARS: {
                p.setColor(Color.WHITE);
                for (int i = 0; i < 220; i++) {
                    p.setAlpha(60 + r.nextInt(195));
                    cv.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.85f, w * 0.0016f * (0.5f + r.nextFloat() * 2f), p);
                }
                Path moon = new Path(), cut = new Path();
                float R = w * 0.07f, cx = w * 0.5f, cy = h * 0.13f;
                moon.addCircle(cx, cy, R, Path.Direction.CW);
                cut.addCircle(cx + R * 0.4f, cy - R * 0.1f, R * 0.85f, Path.Direction.CW);
                moon.op(cut, Path.Op.DIFFERENCE);
                p.setColor(th.accent); p.setAlpha(230);
                cv.drawPath(moon, p);
                break;
            }
            case Themes.LATTICE: {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * 0.003f);
                p.setColor(alpha(th.accent, 38));
                float s = w / 4f;
                for (float y = -s / 2; y < h + s; y += s)
                    for (float x = -s / 2; x < w + s; x += s) {
                        for (int k = 0; k < 2; k++) {
                            cv.save(); cv.translate(x + s / 2, y + s / 2); cv.rotate(k * 45);
                            cv.drawRect(-s * 0.3f, -s * 0.3f, s * 0.3f, s * 0.3f, p);
                            cv.restore();
                        }
                        cv.drawCircle(x + s / 2, y + s / 2, s * 0.14f, p);
                    }
                break;
            }
            case Themes.DUNES: {
                for (int i = 0; i < 4; i++) {
                    float base = h * (0.62f + 0.08f * i), amp = h * (0.03f + 0.01f * i), f = (float) (2 * Math.PI / w) * (0.8f + i * 0.4f), ph = r.nextFloat() * 6f;
                    Path path = new Path(); path.moveTo(0, h);
                    for (int x = 0; x <= w; x += 8) path.lineTo(x, base + amp * (float) Math.sin(x * f + ph));
                    path.lineTo(w, h); path.close();
                    p.setColor(alpha(th.accent, 40 + i * 28));
                    cv.drawPath(path, p);
                }
                p.setColor(alpha(0xFFFFFFFF, 140));
                cv.drawCircle(w * 0.75f, h * 0.14f, w * 0.09f, p);
                break;
            }
            case Themes.ARCHES: {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * 0.004f);
                float cx = w / 2f, bottom = h * 1.02f;
                for (int k = 1; k <= 6; k++) {
                    float rw = w * (0.12f + 0.11f * k), ah = h * (0.14f + 0.045f * k);
                    Path a = new Path();
                    a.moveTo(cx - rw, bottom); a.lineTo(cx - rw, bottom - ah);
                    a.arcTo(new RectF(cx - rw, bottom - ah - rw, cx + rw, bottom - ah + rw), 180, 180);
                    a.lineTo(cx + rw, bottom);
                    p.setColor(alpha(th.accent, 30 + k * 6));
                    cv.drawPath(a, p);
                }
                break;
            }
            case Themes.BOKEH: {
                for (int i = 0; i < 26; i++) {
                    p.setColor(alpha(r.nextBoolean() ? 0xFFFFFFFF : th.accent, 18 + r.nextInt(40)));
                    cv.drawCircle(r.nextFloat() * w, r.nextFloat() * h, w * (0.03f + r.nextFloat() * 0.11f), p);
                }
                break;
            }
            case Themes.WAVES: {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * 0.0035f);
                for (int i = 0; i < 16; i++) {
                    float base = h * (0.55f + 0.03f * i), amp = h * 0.012f, f = (float) (2 * Math.PI / w) * (1.5f + (i % 3) * 0.5f), ph = i * 0.7f;
                    Path path = new Path();
                    for (int x = 0; x <= w; x += 8) {
                        float y = base + amp * (float) Math.sin(x * f + ph);
                        if (x == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                    p.setColor(alpha(th.accent, 25 + i * 3));
                    cv.drawPath(path, p);
                }
                break;
            }
            case Themes.MOSQUE: {
                p.setColor(alpha(0xFFFFE6B0, 70));
                cv.drawCircle(w * 0.5f, h * 0.82f, w * 0.45f, p);
                p.setColor(0xFF140A1C);
                float baseY = h * 0.86f, cx = w / 2f, R = w * 0.17f;
                cv.drawRect(0, baseY, w, h, p);
                cv.drawRect(cx - R * 1.1f, baseY - R * 0.25f, cx + R * 1.1f, baseY + 2, p);
                Path dome = new Path(); dome.moveTo(cx - R, baseY - R * 0.25f);
                dome.arcTo(new RectF(cx - R, baseY - R * 1.25f, cx + R, baseY + R * 0.75f), 180, 180); dome.close();
                cv.drawPath(dome, p);
                cv.drawRect(cx - 3, baseY - R * 1.25f - w * 0.05f, cx + 3, baseY - R * 1.1f, p);
                for (int side = -1; side <= 1; side += 2) {
                    float mx = cx + side * w * 0.36f, mw = w * 0.035f, top = baseY - w * 0.32f;
                    cv.drawRect(mx - mw, top, mx + mw, baseY + 2, p);
                    Path cap = new Path(); cap.moveTo(mx - mw * 1.4f, top); cap.lineTo(mx, top - w * 0.07f); cap.lineTo(mx + mw * 1.4f, top); cap.close();
                    cv.drawPath(cap, p);
                    cv.drawCircle(mx, top - w * 0.075f, 4, p);
                }
                break;
            }
            case Themes.FRAME: {
                p.setStyle(Paint.Style.STROKE);
                for (int i = 0; i < 2; i++) {
                    float in = w * (0.05f + 0.025f * i);
                    p.setStrokeWidth(w * (i == 0 ? 0.004f : 0.0018f));
                    p.setColor(alpha(th.accent, i == 0 ? 160 : 90));
                    cv.drawRoundRect(new RectF(in, in, w - in, h - in), w * 0.05f, w * 0.05f, p);
                }
                break;
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    static void drawText(Context c, Canvas cv, int w, int h, Themes.T th, JSONObject ayah) throws Exception {
        Typeface tf = font(c);
        String text = ayah.getString("t");
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(tf); tp.setColor(th.text);
        if (!th.light) tp.setShadowLayer(w * 0.01f, 0, w * 0.004f, 0x66000000);
        int boxW = (int) (w * 0.8f);
        float size = w * 0.075f;
        StaticLayout lay;
        while (true) {
            tp.setTextSize(size);
            lay = StaticLayout.Builder.obtain(text, 0, text.length(), tp, boxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.4f).build();
            if (lay.getHeight() <= h * 0.34f || size < w * 0.03f) break;
            size *= 0.93f;
        }
        float total = lay.getHeight() + w * 0.16f;
        float top = h * 0.44f - total / 2f;
        cv.save(); cv.translate((w - boxW) / 2f, top); lay.draw(cv); cv.restore();

        Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
        d.setColor(alpha(th.ref, 200));
        float dy = top + lay.getHeight() + w * 0.045f, dm = w * 0.012f;
        Path dia = new Path();
        dia.moveTo(w / 2f, dy - dm); dia.lineTo(w / 2f + dm, dy); dia.lineTo(w / 2f, dy + dm); dia.lineTo(w / 2f - dm, dy); dia.close();
        cv.drawPath(dia, d);
        d.setStrokeWidth(w * 0.002f);
        cv.drawLine(w * 0.3f, dy, w / 2f - dm * 2, dy, d);
        cv.drawLine(w / 2f + dm * 2, dy, w * 0.7f, dy, d);

        TextPaint rp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        rp.setTypeface(tf); rp.setColor(th.ref); rp.setTextSize(w * 0.042f); rp.setTextAlign(Paint.Align.CENTER);
        cv.drawText("سورة " + ayah.getString("s") + " • آية " + ayah.getInt("a"), w / 2f, dy + w * 0.085f, rp);
    }
}
