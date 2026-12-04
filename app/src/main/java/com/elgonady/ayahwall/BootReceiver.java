package com.elgonady.ayahwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Prefs.auto(c)) Scheduler.schedule(c);
        Notifier.schedule(c);
        PrayerManager.schedule(c);
        NurWidget.schedule(c);
        Khatma.schedule(c);
        if (Prefs.needService(c)) UnlockService.start(c);
    }
}
