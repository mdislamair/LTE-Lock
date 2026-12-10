package app.ltelock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Prefs.enabled(c)) return;
        Scheduler.schedule(c);          // next one in 3 hours
        Prefs.setPending(c, true);
        LteAccessibilityService.poke(0);
    }
}
