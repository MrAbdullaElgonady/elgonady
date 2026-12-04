package com.elgonady.ayahwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class NotifReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        boolean morning = i.getBooleanExtra("morning", true);
        if (morning ? Prefs.morningOn(c) : Prefs.eveningOn(c)) Notifier.post(c, morning);
        Notifier.schedule(c); // next day
    }
}
