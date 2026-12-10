package app.ltelock;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

final class Prefs {
    private Prefs() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("ltelock", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return p(c).getBoolean("enabled", true);
    }

    static void setEnabled(Context c, boolean v) {
        p(c).edit().putBoolean("enabled", v).apply();
    }

    /** True when the setting still has to be (re)applied. */
    static boolean pending(Context c) {
        return p(c).getBoolean("pending", false);
    }

    static void setPending(Context c, boolean v) {
        p(c).edit().putBoolean("pending", v).apply();
    }

    static String lastResult(Context c) {
        return p(c).getString("last", "");
    }

    static void setLastResult(Context c, String s) {
        p(c).edit().putString("last", s).apply();
    }

    /** Returns true the first time it is called after each device boot. */
    static boolean markBootIfNew(Context c) {
        int now = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        if (now == -1) return true;
        int old = p(c).getInt("boot_count", -2);
        if (now == old) return false;
        p(c).edit().putInt("boot_count", now).apply();
        return true;
    }

    /** Is our accessibility service switched on in system settings? */
    static boolean serviceEnabled(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        ComponentName me = new ComponentName(c, LteAccessibilityService.class);
        for (String part : s.split(":")) {
            if (me.equals(ComponentName.unflattenFromString(part))) return true;
        }
        return false;
    }
}
