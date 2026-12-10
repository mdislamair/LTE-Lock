package app.ltelock;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Does by itself what you do by hand: opens the hidden phone-info screen,
 * picks SIM 2, picks "LTE only", then closes the screen again.
 * It only ever reads windows of the app that owns that screen.
 */
public class LteAccessibilityService extends AccessibilityService {
    private static final String TAG = "LteLock";
    private static final int ST_SIM = 0, ST_NET = 1, ST_VERIFY = 2;
    private static final Pattern PHONE_N = Pattern.compile("(?i)phone\\s*\\d+");

    static volatile LteAccessibilityService instance;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tryRunnable = this::tryRun;
    private final Runnable tickRunnable = this::tick;

    private boolean running;
    private String allowedPkg = "";
    private long startedAt;
    private int stage, stageTicks, scrolls, attempts, failStreak, netOpenedTick;
    private boolean simOpened, netOpened;

    private final BroadcastReceiver wakeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            requestTry(4000);
        }
    };

    // ---------------------------------------------------------------- lifecycle

    static void poke(long delayMs) {
        LteAccessibilityService s = instance;
        if (s != null) s.requestTry(delayMs);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(wakeReceiver, f);

        boolean newBoot = Prefs.markBootIfNew(this);
        if (Prefs.enabled(this)) {
            Scheduler.schedule(this);
            if (newBoot) Prefs.setPending(this, true);
            if (Prefs.pending(this)) requestTry(Config.BOOT_DELAY_MS);
        }
        refreshTile();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        running = false;
        h.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(wakeReceiver);
        } catch (Exception ignored) {
        }
        return super.onUnbind(intent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    void requestTry(long delayMs) {
        h.removeCallbacks(tryRunnable);
        h.postDelayed(tryRunnable, delayMs);
    }

    private void refreshTile() {
        try {
            TileService.requestListeningState(this, new ComponentName(this, LteTileService.class));
        } catch (Exception ignored) {
        }
    }

    // ---------------------------------------------------------------- run control

    private void tryRun() {
        if (running || !Prefs.enabled(this) || !Prefs.pending(this)) return;
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (km != null && km.isKeyguardLocked()) return;   // runs after unlock
        if (pm != null && !pm.isInteractive()) return;     // runs when screen turns on
        start();
    }

    private void start() {
        String pkg = launchScreen();
        if (pkg == null) {
            finish(false, "no screen");
            return;
        }
        running = true;
        allowedPkg = pkg;
        startedAt = SystemClock.elapsedRealtime();
        scrolls = 0;
        attempts = 0;
        simOpened = false;
        netOpened = false;
        goStage(Config.SIM_TEXT.isEmpty() ? ST_NET : ST_SIM);
        h.postDelayed(tickRunnable, 1500);
    }

    private String launchScreen() {
        for (String[] s : Config.SCREENS) {
            try {
                Intent i = new Intent();
                i.setClassName(s[0], s[1]);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                return s[0];
            } catch (Exception e) {
                Log.w(TAG, "cannot open " + s[1] + ": " + e);
            }
        }
        return null;
    }

    private void goStage(int s) {
        stage = s;
        stageTicks = 0;
    }

    private void tick() {
        if (!running) return;
        stageTicks++;
        if (SystemClock.elapsedRealtime() - startedAt > 50_000) {
            finish(false, "timeout s" + stage);
            return;
        }
        try {
            List<AccessibilityNodeInfo> nodes = allNodes();
            if (stage == ST_SIM) stepSim(nodes);
            else if (stage == ST_NET) stepNet(nodes);
            else stepVerify(nodes);
        } catch (Throwable t) {
            Log.e(TAG, "tick error", t);
            finish(false, "error");
            return;
        }
        if (running) h.postDelayed(tickRunnable, 700);
    }

    // ---------------------------------------------------------------- steps

    private void stepSim(List<AccessibilityNodeInfo> nodes) {
        String target = Config.SIM_TEXT;
        if (simOpened) {
            AccessibilityNodeInfo item = findExact(nodes, target);
            if (item != null) {
                click(item);
                simOpened = false;
                goStage(ST_NET);
                return;
            }
        }
        AccessibilityNodeInfo sp = null;
        for (AccessibilityNodeInfo n : nodes) {
            if (isCls(n, "Spinner") && PHONE_N.matcher(firstText(n, 0)).matches()) {
                sp = n;
                break;
            }
        }
        if (sp == null) {
            if (stageTicks > 8) goStage(ST_NET);   // this screen has no SIM selector
            return;
        }
        if (firstText(sp, 0).equalsIgnoreCase(target)) {
            goStage(ST_NET);
            return;
        }
        if (!simOpened) {
            click(sp);
            simOpened = true;
            return;
        }
        if (stageTicks > 20) {
            finish(false, "sim");
            return;
        }
        scrollSome(nodes);
    }

    private void stepNet(List<AccessibilityNodeInfo> nodes) {
        if (!hasLabel(nodes)) {
            if (stageTicks > 3) {
                if (scrolls++ < 20) scrollSome(nodes);
                else finish(false, "net label");
            }
            return;
        }
        AccessibilityNodeInfo sp = findNetSpinner(nodes);
        if (sp == null) {
            if (scrolls++ < 20) scrollSome(nodes);
            else finish(false, "net spinner");
            return;
        }
        if (firstText(sp, 0).equalsIgnoreCase(Config.TARGET)) {
            if (attempts == 0) finish(true, "already");
            else goStage(ST_VERIFY);
            return;
        }
        if (!netOpened) {
            click(sp);
            netOpened = true;
            netOpenedTick = stageTicks;
            return;
        }
        AccessibilityNodeInfo item = findExact(nodes, Config.TARGET);
        if (item != null) {
            click(item);
            netOpened = false;
            attempts++;
            goStage(ST_VERIFY);
            return;
        }
        if (stageTicks - netOpenedTick > 14) {
            finish(false, "net option");
            return;
        }
        scrollSome(nodes);      // option not visible yet: scroll the open list
    }

    private void stepVerify(List<AccessibilityNodeInfo> nodes) {
        if (stageTicks < 3) return;     // let the screen settle
        AccessibilityNodeInfo sp = findNetSpinner(nodes);
        if (sp != null && firstText(sp, 0).equalsIgnoreCase(Config.TARGET)) {
            finish(true, "set");
            return;
        }
        if (stageTicks > 6) {
            if (attempts < 2) {
                netOpened = false;
                goStage(ST_NET);
            } else {
                finish(false, "verify");
            }
        }
    }

    // ---------------------------------------------------------------- finishing

    private void finish(boolean ok, String code) {
        running = false;
        h.removeCallbacks(tickRunnable);
        String stamp = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        Log.i(TAG, "finish ok=" + ok + " code=" + code);
        if (ok) {
            failStreak = 0;
            Prefs.setPending(this, false);
            Prefs.setLastResult(this, "OK " + stamp + ("already".equals(code) ? " (already)" : ""));
        } else {
            Prefs.setLastResult(this, "Failed: " + code + " " + stamp);
            if (++failStreak <= 2) {
                requestTry(120_000);        // try again in 2 minutes
            } else {
                failStreak = 0;
                Prefs.setPending(this, false);   // next 3-hour alarm tries again
            }
        }
        refreshTile();
        exitScreen(0);
    }

    /** Press Back until the phone-info screen is gone (never touches other apps). */
    private void exitScreen(final int n) {
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (n >= 3 || running || allowedPkg.isEmpty()) return;
                if (screenVisible()) {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                    exitScreen(n + 1);
                }
            }
        }, n == 0 ? 500 : 700);
    }

    private boolean screenVisible() {
        for (AccessibilityNodeInfo n : allNodes()) {
            if (txt(n).toLowerCase(Locale.ROOT).contains("network type")) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- node helpers

    /** All nodes of the target app's windows, top-most window first. */
    private List<AccessibilityNodeInfo> allNodes() {
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        List<AccessibilityWindowInfo> ws = getWindows();
        if (ws != null && !ws.isEmpty()) {
            for (AccessibilityWindowInfo w : ws) addRoot(w.getRoot(), out);
        } else {
            addRoot(getRootInActiveWindow(), out);
        }
        return out;
    }

    private void addRoot(AccessibilityNodeInfo root, List<AccessibilityNodeInfo> out) {
        if (root == null) return;
        if (!allowedPkg.equals(String.valueOf(root.getPackageName()))) return;
        flatten(root, out, 0);
    }

    private void flatten(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 40) return;
        out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) flatten(n.getChild(i), out, depth + 1);
    }

    private static String txt(AccessibilityNodeInfo n) {
        CharSequence t = n.getText();
        if (t == null) t = n.getContentDescription();
        return t == null ? "" : t.toString().trim();
    }

    private static boolean isCls(AccessibilityNodeInfo n, String suffix) {
        CharSequence c = n.getClassName();
        return c != null && c.toString().endsWith(suffix);
    }

    private static String firstText(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 6) return "";
        String t = txt(n);
        if (!t.isEmpty()) return t;
        for (int i = 0; i < n.getChildCount(); i++) {
            String s = firstText(n.getChild(i), depth + 1);
            if (!s.isEmpty()) return s;
        }
        return "";
    }

    private static boolean underSpinner(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo p = n;
        int guard = 0;
        while (p != null && guard++ < 12) {
            if (isCls(p, "Spinner")) return true;
            p = p.getParent();
        }
        return false;
    }

    /** A node with exactly this text that is NOT the dropdown's own displayed value. */
    private static AccessibilityNodeInfo findExact(List<AccessibilityNodeInfo> nodes, String text) {
        for (AccessibilityNodeInfo n : nodes) {
            if (txt(n).equalsIgnoreCase(text) && !underSpinner(n)) return n;
        }
        return null;
    }

    private static boolean hasLabel(List<AccessibilityNodeInfo> nodes) {
        for (AccessibilityNodeInfo n : nodes) {
            if (txt(n).toLowerCase(Locale.ROOT).startsWith(Config.LABEL)) return true;
        }
        return false;
    }

    /** The first dropdown that comes after the "Set preferred network type" label. */
    private static AccessibilityNodeInfo findNetSpinner(List<AccessibilityNodeInfo> nodes) {
        int li = -1;
        for (int i = 0; i < nodes.size(); i++) {
            if (txt(nodes.get(i)).toLowerCase(Locale.ROOT).startsWith(Config.LABEL)) {
                li = i;
                break;
            }
        }
        if (li < 0) return null;
        for (int j = li + 1; j < nodes.size(); j++) {
            if (isCls(nodes.get(j), "Spinner")) return nodes.get(j);
        }
        return null;
    }

    private static boolean click(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo c = n;
        int guard = 0;
        while (c != null && !c.isClickable() && guard++ < 8) c = c.getParent();
        return c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private static void scrollSome(List<AccessibilityNodeInfo> nodes) {
        for (AccessibilityNodeInfo n : nodes) {
            if (n.isScrollable()) {
                n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                return;
            }
        }
    }
}
