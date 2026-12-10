package app.ltelock;

/**
 * Everything device-specific lives here. If the app reports a failure, this is
 * the file to adjust (the words must match what your phone shows on screen).
 */
final class Config {
    private Config() {}

    /** Hidden "Phone information" screens to try, in order: {package, activity class}. */
    static final String[][] SCREENS = {
            {"com.android.settings", "com.android.settings.RadioInfo"},
            {"com.android.phone", "com.android.phone.settings.RadioInfo"},
    };

    /**
     * What the SIM/phone selector on that screen shows for SIM 2.
     * "Phone 0" = SIM 1, "Phone 1" = SIM 2. Use "" to skip this step.
     */
    static final String SIM_TEXT = "Phone 1";

    /** Start of the label above the network-type dropdown (lower-case). */
    static final String LABEL = "set preferred network type";

    /** The dropdown entry to choose. */
    static final String TARGET = "LTE only";

    /** How often to re-apply the setting. */
    static final long INTERVAL_MS = 3L * 60 * 60 * 1000;

    /** Wait after boot / service start before touching the phone-info screen. */
    static final long BOOT_DELAY_MS = 25_000;
}
