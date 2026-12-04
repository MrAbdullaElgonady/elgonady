package com.elgonady.ayahwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class PrayerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if ("com.elgonady.ayahwall.PRAYER".equals(i.getAction()) && PPrefs.on(c)) {
            // find the prayer whose time is now (within 10 minutes back)
            long now = System.currentTimeMillis();
            long[] t = PrayerManager.dayMillis(c, 0);
            for (int k = 0; k < 5; k++) {
                long at = t[PPrefs.PRAYER_IDX[k]];
                if (PPrefs.prayerOn(c, k) && at > 0 && now >= at - 5000 && now - at < 10 * 60_000) { PrayerManager.notifyPrayer(c, k); break; }
            }
        }
        PrayerManager.refreshLocation(c);
        PrayerManager.schedule(c);
    }
}
