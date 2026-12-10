package app.ltelock;

import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class LteTileService extends TileService {

    @Override
    public void onStartListening() {
        refresh();
    }

    @Override
    public void onClick() {
        if (!Prefs.serviceEnabled(this)) {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivityAndCollapse(i);
            return;
        }
        boolean on = !Prefs.enabled(this);
        Prefs.setEnabled(this, on);
        if (on) {
            Scheduler.schedule(this);
            Prefs.setPending(this, true);       // apply right away
            LteAccessibilityService.poke(1500);
        } else {
            Scheduler.cancel(this);
            Prefs.setPending(this, false);
        }
        refresh();
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean svc = Prefs.serviceEnabled(this);
        boolean on = Prefs.enabled(this);
        t.setLabel(getString(R.string.tile_label));
        t.setState(svc && on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) {
            String sub;
            if (!svc) sub = "Enable accessibility";
            else if (!on) sub = "Off";
            else {
                String last = Prefs.lastResult(this);
                sub = last.isEmpty() ? "On" : last;
            }
            t.setSubtitle(sub);
        }
        t.updateTile();
    }
}
