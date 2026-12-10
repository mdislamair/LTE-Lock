package app.ltelock;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

/** No screen of its own: opens Accessibility settings once, or says the app is active. */
public class SetupActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Prefs.serviceEnabled(this)) {
            Toast.makeText(this, "Turn on \"LTE Lock\" in Accessibility", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } else {
            Toast.makeText(this, "LTE Lock is active. Use the Quick Settings tile to turn it on/off.",
                    Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
