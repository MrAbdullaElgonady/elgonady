package com.elgonady.ayahwall;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.work.*;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    static final String WORK = "ayah_wall";
    static final int[] MINUTES = {15, 60, 360, 1440};
    static final String[] LABELS = {"كل 15 دقيقة", "كل ساعة", "كل 6 ساعات", "كل يوم"};

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(60, 60, 60, 60);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("آيات على شاشة القفل");
        title.setTextSize(24); title.setGravity(Gravity.CENTER); title.setTextColor(Color.BLACK);
        root.addView(title);

        Button now = new Button(this);
        now.setText("غيّر الخلفية الآن");
        now.setOnClickListener(v -> new Thread(() -> {
            String msg;
            try { Applier.apply(this); msg = "تم تغيير خلفية القفل"; }
            catch (Exception e) { msg = "حصل خطأ: " + e.getMessage(); }
            final String m = msg;
            runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
        }).start());
        root.addView(now);

        TextView lbl = new TextView(this);
        lbl.setText("التغيير التلقائي:"); lbl.setGravity(Gravity.CENTER); lbl.setPadding(0, 40, 0, 10);
        root.addView(lbl);
        Spinner sp = new Spinner(this);
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, LABELS));
        sp.setSelection(3);
        root.addView(sp);

        Button on = new Button(this);
        on.setText("شغّل التغيير التلقائي");
        on.setOnClickListener(v -> {
            PeriodicWorkRequest r = new PeriodicWorkRequest.Builder(WallWorker.class, MINUTES[sp.getSelectedItemPosition()], TimeUnit.MINUTES).build();
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, r);
            Toast.makeText(this, "اشتغل: " + LABELS[sp.getSelectedItemPosition()], Toast.LENGTH_LONG).show();
        });
        root.addView(on);
        Button off = new Button(this);
        off.setText("أوقف التغيير التلقائي");
        off.setOnClickListener(v -> { WorkManager.getInstance(this).cancelUniqueWork(WORK); Toast.makeText(this, "اتوقف", Toast.LENGTH_SHORT).show(); });
        root.addView(off);

        TextView note = new TextView(this);
        note.setText("لو الموبايل بيقتل التطبيقات في الخلفية (شاومي/سامسونج)، فعّل «بدون قيود» للبطارية للتطبيق.\nنص الآيات: رسم عثماني من Tanzil عبر api.alquran.cloud");
        note.setTextSize(12); note.setGravity(Gravity.CENTER); note.setPadding(0, 40, 0, 0);
        root.addView(note);
        setContentView(root);
    }
}
