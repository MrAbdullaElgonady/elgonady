package com.elgonady.ayahwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(final Context c, Intent i) {
        if (!Prefs.auto(c)) return;
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try { Applier.applyIfDue(c); } catch (Exception ignored) { }
            pr.finish();
        }).start();
    }
}
