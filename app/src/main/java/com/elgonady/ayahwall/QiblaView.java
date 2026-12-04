package com.elgonady.ayahwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;

/** Compass: the gold arrow points to the Qibla. Uses the rotation-vector sensor; no network. */
public class QiblaView extends View implements SensorEventListener {
    float azimuth = 0; boolean hasSensor = false; double qibla; float decl = 0; int txt, acc;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    SensorManager sm;

    public QiblaView(Context c, int txt, int acc) {
        super(c); this.txt = txt; this.acc = acc;
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        setLocation();
    }

    void setLocation() {
        double[] ll = PPrefs.location(getContext());
        qibla = PrayerCalc.qibla(ll[0], ll[1]);
        decl = new GeomagneticField((float) ll[0], (float) ll[1], 0, System.currentTimeMillis()).getDeclination();
    }

    public boolean start() {
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (s == null) return false;
        hasSensor = sm.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
        return hasSensor;
    }
    public void stop() { sm.unregisterListener(this); }

    @Override public void onSensorChanged(SensorEvent e) {
        float[] r = new float[9], o = new float[3];
        SensorManager.getRotationMatrixFromVector(r, e.values);
        SensorManager.getOrientation(r, o);
        azimuth = (float) ((Math.toDegrees(o[0]) + decl + 360) % 360);
        invalidate();
    }
    @Override public void onAccuracyChanged(Sensor s, int a) { }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, R = Math.min(w, h) / 2 - 12;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setColor(txt & 0x55FFFFFF | 0x33000000);
        c.drawCircle(cx, cy, R, p);
        // north tick rotates against device heading
        c.save(); c.rotate(-azimuth, cx, cy);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFC0392B); p.setTextSize(30); p.setTextAlign(Paint.Align.CENTER);
        c.drawText("N", cx, cy - R + 36, p);
        // qibla arrow
        c.rotate((float) qibla, cx, cy);
        Path a = new Path();
        a.moveTo(cx, cy - R + 50); a.lineTo(cx - 22, cy); a.lineTo(cx + 22, cy); a.close();
        p.setColor(0xFFC9A646); c.drawPath(a, p);
        p.setColor(acc); c.drawCircle(cx, cy, 10, p);
        c.restore();
    }
}
