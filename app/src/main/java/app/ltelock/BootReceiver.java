package app.ltelock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Prefs.enabled(c)) {
            Prefs.markBootIfNew(c);
            return;
        }
        Scheduler.schedule(c);
        String a = i.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a)
                || "android.intent.action.QUICKBOOT_POWERON".equals(a)) {
            if (Prefs.markBootIfNew(c)) Prefs.setPending(c, true);
            LteAccessibilityService.poke(Config.BOOT_DELAY_MS);
        }
    }
}
