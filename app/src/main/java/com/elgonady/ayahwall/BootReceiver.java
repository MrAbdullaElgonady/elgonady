package com.elgonady.ayahwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserManager;

/** Re-arms everything after a reboot, an app update, a timezone change or a manual clock change. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        try { SalahReminder.schedule(c); } catch (Throwable ignored) { }
        boolean locked = false;
        try {
            UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
            locked = um != null && !um.isUserUnlocked();
        } catch (Throwable ignored) { }
        if (locked) {
            // Right after a reboot, before the first unlock: only the prayer alarm can be restored,
            // from the small copy kept in device-protected storage. Everything else waits for the unlock.
            try { PrayerManager.scheduleLocked(c); } catch (Throwable ignored) { }
            return;
        }
        try { if (Prefs.auto(c)) Scheduler.schedule(c); } catch (Throwable ignored) { }
        try { Notifier.schedule(c); } catch (Throwable ignored) { }
        try { PrayerManager.schedule(c); } catch (Throwable ignored) { }
        try { NurWidget.schedule(c); } catch (Throwable ignored) { }
        try { Khatma.schedule(c); } catch (Throwable ignored) { }
        try { if (Prefs.needService(c)) UnlockService.start(c); } catch (Throwable ignored) { }
    }
}
