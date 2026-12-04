package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.*;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.File;
import java.util.Random;

public class Renderer {
    public static class Content {
        public final String text, ref; public final Ayat.A ayah;
        public Content(String text, String ref, Ayat.A ayah) { this.text = text; this.ref = ref; this.ayah = ayah; }
    }

    public static File photoFile(Context c) { return new File(c.getFilesDir(), "photo.jpg"); }

    static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    public static Bitmap render(Context c, int w, int h, Themes.T th, Content ct, long seed) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Random r = new Random(seed);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (th.style == Themes.PHOTO) {
            drawPhoto(c, cv, w, h, p);
        } else {
            p.setShader(new LinearGradient(0, 0, 0, h, th.top, th.bottom, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            p.setShader(null);
            decorate(cv, w, h, th, r, p);
        }
        drawText(c, cv, w, h, th, ct);
        return bmp;
    }

    static void drawPhoto(Context c, Canvas cv, int w, int h, Paint p) {
        Bitmap ph = null;
        try { ph = BitmapFactory.decodeFile(photoFile(c).getAbsolutePath()); } catch (Throwable ignored) { }
        if (ph == null) { cv.drawColor(0xFF222222); return; }
        float sc = Math.max(w / (float) ph.getWidth(), h / (float) ph.getHeight());
        float dw = ph.getWidth() * sc, dh = ph.getHeight() * sc;
        cv.drawBitmap(ph, null, new RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f), p);
        ph.recycle();
        p.setShader(new LinearGradient(0, 0, 0, h, 0x55000000, 0x99000000, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        p.setShader(null);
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
            case Themes.MOUNTAINS: {
                p.setColor(alpha(0xFFFFF2C8, 200));
                cv.drawCircle(w * 0.7f, h * 0.55f, w * 0.1f, p);
                for (int i = 0; i < 4; i++) {
                    float base = h * (0.66f + 0.07f * i);
                    float amp = h * (0.07f - 0.01f * i);
                    Path path = new Path(); path.moveTo(0, h);
                    float ph1 = r.nextFloat() * 6, ph2 = r.nextFloat() * 6;
                    for (int x = 0; x <= w; x += 6) {
                        float fx = x / (float) w;
                        float y = base - amp * (0.6f * (float) Math.abs(Math.sin(fx * (3 + i) * 3.14159f + ph1)) + 0.4f * (float) Math.abs(Math.sin(fx * (7 + i) * 3.14159f + ph2)));
                        path.lineTo(x, y);
                    }
                    path.lineTo(w, h); path.close();
                    p.setColor(alpha(th.accent, 70 + i * 45));
                    cv.drawPath(path, p);
                }
                break;
            }
            case Themes.AURORA: {
                for (int i = 0; i < 3; i++) {
                    float base = h * (0.18f + 0.12f * i), amp = h * 0.05f, f = (float) (2 * Math.PI / w) * (0.9f + i * 0.5f), ph = r.nextFloat() * 6f;
                    Path path = new Path(); path.moveTo(0, base + h * 0.25f);
                    for (int x = 0; x <= w; x += 8) path.lineTo(x, base + amp * (float) Math.sin(x * f + ph));
                    path.lineTo(w, base + h * 0.25f); path.close();
                    p.setShader(new LinearGradient(0, base - amp, 0, base + h * 0.25f, alpha(th.accent, 120), alpha(th.accent, 0), Shader.TileMode.CLAMP));
                    cv.drawPath(path, p);
                }
                p.setShader(null);
                p.setColor(Color.WHITE);
                for (int i = 0; i < 90; i++) { p.setAlpha(50 + r.nextInt(180)); cv.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.7f, w * 0.0014f * (0.5f + r.nextFloat() * 2), p); }
                break;
            }
            case Themes.HEX: {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * 0.003f);
                p.setColor(alpha(th.accent, 46));
                float rr = w * 0.09f, dx = rr * 1.732f, dy = rr * 1.5f;
                int row = 0;
                for (float y = -rr; y < h + rr; y += dy, row++) {
                    for (float x = (row % 2 == 0 ? 0 : dx / 2) - dx; x < w + dx; x += dx) {
                        Path hx = new Path();
                        for (int k = 0; k < 6; k++) {
                            double ang = Math.toRadians(60 * k - 30);
                            float px = x + rr * (float) Math.cos(ang), py = y + rr * (float) Math.sin(ang);
                            if (k == 0) hx.moveTo(px, py); else hx.lineTo(px, py);
                        }
                        hx.close(); cv.drawPath(hx, p);
                    }
                }
                break;
            }
            case Themes.RAYS: {
                float cx = w / 2f, cy = h * 0.92f;
                p.setColor(alpha(th.accent, 40));
                for (int k = 0; k < 18; k++) {
                    double a0 = Math.PI + k * Math.PI / 18, a1 = a0 + Math.PI / 36;
                    float L = h * 1.2f;
                    Path ray = new Path(); ray.moveTo(cx, cy);
                    ray.lineTo(cx + L * (float) Math.cos(a0), cy + L * (float) Math.sin(a0));
                    ray.lineTo(cx + L * (float) Math.cos(a1), cy + L * (float) Math.sin(a1)); ray.close();
                    cv.drawPath(ray, p);
                }
                p.setColor(alpha(th.accent, 180));
                cv.drawCircle(cx, cy, w * 0.12f, p);
                break;
            }
            case Themes.PETALS: {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w * 0.003f);
                p.setColor(alpha(th.accent, 48));
                float rad = w * 0.12f, dx = rad, dy = rad * 0.866f;
                int row = 0;
                for (float y = -rad; y < h + rad; y += dy, row++)
                    for (float x = (row % 2 == 0 ? 0 : dx / 2) - dx; x < w + dx; x += dx) cv.drawCircle(x, y, rad, p);
                break;
            }
            case Themes.MOONGLOW: {
                p.setShader(new RadialGradient(w * 0.75f, h * 0.16f, w * 0.55f, alpha(th.accent, 120), alpha(th.accent, 0), Shader.TileMode.CLAMP));
                cv.drawCircle(w * 0.75f, h * 0.16f, w * 0.55f, p);
                p.setShader(null);
                p.setColor(alpha(th.accent, 235));
                cv.drawCircle(w * 0.75f, h * 0.16f, w * 0.07f, p);
                p.setColor(Color.WHITE);
                for (int i = 0; i < 60; i++) { p.setAlpha(40 + r.nextInt(160)); cv.drawCircle(r.nextFloat() * w, r.nextFloat() * h, w * 0.0013f * (0.5f + r.nextFloat() * 2), p); }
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

    static void drawText(Context c, Canvas cv, int w, int h, Themes.T th, Content ct) throws Exception {
        Typeface tf = Fonts.get(c, Prefs.font(c));
        String text = ct.text;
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
        boolean hasRef = ct.ref != null && !ct.ref.isEmpty();
        float total = lay.getHeight() + (hasRef ? w * 0.16f : 0);
        float top = h * 0.44f - total / 2f;
        cv.save(); cv.translate((w - boxW) / 2f, top); lay.draw(cv); cv.restore();
        if (!hasRef) return;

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
        cv.drawText(ct.ref, w / 2f, dy + w * 0.085f, rp);
    }
}
