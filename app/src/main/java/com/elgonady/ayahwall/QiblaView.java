package com.elgonady.ayahwall;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.widget.TextView;

/**
 * Qibla compass. Uses the rotation-vector sensor, falls back to accelerometer + magnetometer,
 * smooths the heading, corrects for magnetic declination, and turns green with one short buzz
 * when the phone faces the qibla.
 */
public class QiblaView extends View implements SensorEventListener {
    private static final float ALPHA = 0.18f;

    double qibla; float decl;
    float heading = 0; boolean have = false;
    int txt, acc, green = 0xFF0B7A48, gold = 0xFFE9C46A;
    boolean aligned = false, armed = true, listening = false, ok = false;
    int accuracy = -1;
    long declAt = 0, lastBuzz = 0;
    TextView status;

    SensorManager sm;
    Sensor rot, accS, magS;
    final float[] rMat = new float[9], o = new float[3];
    final float[] accV = new float[3], magV = new float[3];
    boolean haveAcc = false, haveMag = false;

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();

    public QiblaView(Context c, int txt, int acc) {
        super(c);
        this.txt = txt; this.acc = acc;
        if ((c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES) { green = 0xFF34D399; gold = 0xFFF0D48A; }
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        setLocation();
    }

    public void setStatus(TextView t) { status = t; updateStatus(); }

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ayahwall", Context.MODE_PRIVATE); }
    public static boolean buzzOn(Context c) { return sp(c).getBoolean("qBuzz", true); }
    public static void setBuzz(Context c, boolean v) { sp(c).edit().putBoolean("qBuzz", v).apply(); }

    void setLocation() {
        double[] ll = PPrefs.location(getContext());
        qibla = PrayerCalc.qibla(ll[0], ll[1]);
        decl = new GeomagneticField((float) ll[0], (float) ll[1], 0, System.currentTimeMillis()).getDeclination();
        declAt = System.currentTimeMillis();
    }

    /** Registers the sensors. Safe to call again after stop(). */
    public boolean start() {
        if (listening) return ok;
        rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rot != null) ok = sm.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI);
        if (!ok) {
            accS = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            magS = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            if (accS != null && magS != null) {
                ok = sm.registerListener(this, accS, SensorManager.SENSOR_DELAY_UI)
                    && sm.registerListener(this, magS, SensorManager.SENSOR_DELAY_UI);
            }
        }
        listening = ok;
        return ok;
    }

    public void stop() {
        if (sm != null) sm.unregisterListener(this);
        listening = false;
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); start(); }
    @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }

    static float norm(float d) { d %= 360f; if (d < 0) d += 360f; return d; }
    static float diff(float a, float b) { float d = norm(a - b); return d > 180f ? d - 360f : d; }

    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rMat, e.values);
        } else if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            System.arraycopy(e.values, 0, accV, 0, 3); haveAcc = true;
            if (!haveMag) return;
            if (!SensorManager.getRotationMatrix(rMat, null, accV, magV)) return;
        } else if (e.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            System.arraycopy(e.values, 0, magV, 0, 3); haveMag = true;
            if (!haveAcc) return;
            if (!SensorManager.getRotationMatrix(rMat, null, accV, magV)) return;
        } else return;

        SensorManager.getOrientation(rMat, o);
        float raw = norm((float) Math.toDegrees(o[0]));
        if (System.currentTimeMillis() - declAt > 60000) setLocation();
        float target = norm(raw + decl);

        if (!have) { heading = target; have = true; }
        else {
            float d = diff(target, heading);
            if (Math.abs(d) > 90f) heading = target;           // fast turn: jump instead of crawling
            else heading = norm(heading + ALPHA * d);
        }

        float q = diff((float) qibla, heading);
        boolean now = Math.abs(q) <= 3f;
        if (now && !aligned) { aligned = true; if (armed) buzz(); }
        if (!now && aligned) aligned = false;
        if (Math.abs(q) > 8f) armed = true;
        invalidate();
        updateStatus();
    }

    void buzz() {
        if (!buzzOn(getContext())) return;
        if (System.currentTimeMillis() - lastBuzz < 4000) return;
        armed = false; lastBuzz = System.currentTimeMillis();
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(45);
        } catch (Throwable ignored) { }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { accuracy = a; updateStatus(); }

    void updateStatus() {
        if (status == null) return;
        if (!ok) { status.setText("الموبايل مفيهوش حساس بوصلة. اتجاه القبلة بالدرجات فوق من الشمال الحقيقي."); return; }
        if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
            status.setText("دقّة البوصلة ضعيفة: حرّك الموبايل على شكل ٨ وابعد عن المعادن والمغناطيس.");
            status.setTextColor(acc);
            return;
        }
        if (!have) { status.setText("ثبّت الموبايل أفقي لحظة..."); status.setTextColor(txt); return; }
        float q = diff((float) qibla, heading);
        if (Math.abs(q) <= 3f) { status.setText("أنت على القبلة"); status.setTextColor(green); }
        else {
            String dir = q > 0 ? "يمين" : "شمال";
            status.setText("لف الموبايل " + dir + " حوالي " + Math.round(Math.abs(q)) + "°");
            status.setTextColor(txt);
        }
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, R = Math.min(w, h) / 2 - 12;
        int ring = (txt & 0x00FFFFFF) | 0x55000000;

        // ---- the dial never moves: it is the phone itself
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(ring);
        c.drawCircle(cx, cy, R, p);
        p.setStrokeWidth(2);
        for (int deg = 0; deg < 360; deg += 15) {
            boolean big = deg % 90 == 0;
            c.save(); c.rotate(deg, cx, cy);
            p.setColor(big ? ((txt & 0x00FFFFFF) | 0x88000000) : ring);
            c.drawLine(cx, cy - R, cx, cy - R + (big ? 18 : 9), p);
            c.restore();
        }

        // ---- the marker at the top: the way the top of the phone is pointing
        p.setStyle(Paint.Style.FILL);
        p.setColor(aligned ? green : (acc & 0x00FFFFFF) | 0xAA000000);
        path.reset();
        path.moveTo(cx - R * 0.055f, cy - R);
        path.lineTo(cx + R * 0.055f, cy - R);
        path.lineTo(cx, cy - R + R * 0.075f);
        path.close();
        c.drawPath(path, p);

        // ---- only the needle moves: the qibla relative to the phone
        float rel = have ? diff((float) qibla, heading) : 0f;
        c.save();
        c.rotate(rel, cx, cy);
        float tipY = cy - R + R * 0.30f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(aligned ? green : gold);
        path.reset();
        path.moveTo(cx, tipY);
        path.lineTo(cx - R * 0.09f, cy);
        path.lineTo(cx + R * 0.09f, cy);
        path.close();
        c.drawPath(path, p);
        // the Kaaba at the tip
        float ks = R * 0.17f, kx = cx, ky = tipY - ks * 0.55f;
        p.setColor(aligned ? green : 0xFF2E2E2E);
        c.drawRoundRect(kx - ks / 2f, ky - ks / 2f, kx + ks / 2f, ky + ks / 2f, ks * 0.12f, ks * 0.12f, p);
        p.setColor(0xFFE9C46A);
        c.drawRect(kx - ks / 2f, ky - ks * 0.16f, kx + ks / 2f, ky + ks * 0.02f, p);
        p.setColor(0xFFF4FBF7);
        c.drawRect(kx - ks * 0.10f, ky + ks * 0.10f, kx + ks * 0.10f, ky + ks / 2f, p);
        // hub
        p.setColor(aligned ? green : (acc & 0x00FFFFFF) | 0xCC000000);
        c.drawCircle(cx, cy, R * 0.05f, p);
        c.restore();
    }
}
