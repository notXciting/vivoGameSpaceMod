package com.gamespace.helper;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Two-thumb launch": while the phone is physically held sideways (landscape) and the launcher is
 * on screen, resting two fingers on the two opposite ends of the display for 0.6 s opens Game Space.
 *
 * No overlay windows are used (they used to block taps on app icons). Instead the service reads the
 * raw multitouch stream of the touchscreen through Shizuku ("getevent"), parses the MT events and
 * checks that two contacts rest at the two ends of the panel's long axis. Works without root because
 * Shizuku runs the command as the adb shell user.
 */
public class TwoThumbService extends Service {
    public static final String PREFS = "gs_apps_prefs";
    public static final String KEY_ENABLED = "two_thumb_enabled";
    private static final String TAG = "GsTwoThumb";
    private static final String CHANNEL = "gs_two_thumb";
    private static final String CHANNEL_QUIET = "gs_two_thumb_quiet";
    private static final int NOTIFY_ID = 20261;
    private static final long HOLD_MS = 600;
    private static final int ABS_MT_SLOT = 0x2f;
    private static final int ABS_MT_POSITION_X = 0x35;
    private static final int ABS_MT_POSITION_Y = 0x36;
    private static final int ABS_MT_TRACKING_ID = 0x39;
    private static final int SYN_MT_REPORT = 2;

    private SensorManager sensorManager;
    private volatile boolean physicalLandscape;
    private volatile boolean stopRequested;
    private Thread streamThread;
    private Process streamProc;
    private volatile String baseStatus = "starting";
    private volatile String hint = "";

    // panel geometry (raw touch coordinates, fixed to the physical panel)
    private volatile int maxX = 0;
    private volatile int maxY = 0;

    // gesture state, only touched by the stream thread / main handler
    private long holdStart;
    private boolean fired;
    private volatile boolean endsLatched;
    private boolean loggedFirstEvent = false;
    private long eventCount = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());

    /** Fires after HOLD_MS of both thumbs resting at the two ends, even if no further input events arrive. */
    private final Runnable holdRunnable = new Runnable() {
        public void run() {
            try {
                if (!endsLatched || fired) return;
                if (!(physicalLandscape || configLandscape())) {
                    Log.i(TAG, "hold finished but not landscape -> waiting");
                    return;
                }
                fired = true;
                setHint(" · triggered");
                Log.i(TAG, "hold finished -> onGesture");
                onGesture();
            } catch (Throwable t) {
            }
        }
    };

    private final SensorEventListener gravityListener = new SensorEventListener() {
        public void onSensorChanged(SensorEvent ev) {
            try {
                float gx = ev.values[0];
                float gy = ev.values[1];
                // upright portrait: |gy| ~ 9.8, |gx| ~ 0 ; held sideways: |gx| ~ 9.8
                boolean land = Math.abs(gx) > 3.0f && Math.abs(gx) > Math.abs(gy) * 1.15f;
                if (land != physicalLandscape) {
                    physicalLandscape = land;
                    Log.i(TAG, "physical landscape=" + land + " gx=" + (int) gx + " gy=" + (int) gy);
                    publish();
                }
            } catch (Throwable t) {
            }
        }

        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    public static boolean isEnabled(Context c) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context c, boolean on) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putBoolean(KEY_ENABLED, on).commit();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            startForegroundCompat();
        } catch (Throwable t) {
            Log.e(TAG, "startForeground fail", t);
        }
        try {
            sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            if (sensorManager != null) {
                Sensor acc = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                if (acc != null) {
                    sensorManager.registerListener(gravityListener, acc, SensorManager.SENSOR_DELAY_UI);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "sensor register fail", t);
        }
        startStreamThread();
    }

    private void startForegroundCompat() {
        Notification n = buildNotification();
        startForeground(NOTIFY_ID, n);
    }

    private Notification buildNotification() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            try {
                nm.deleteNotificationChannel(CHANNEL);
            } catch (Throwable t) {
            }
            NotificationChannel ch = new NotificationChannel(CHANNEL_QUIET, "Two-thumb launch (quiet)", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            nm.createNotificationChannel(ch);
            b = new Notification.Builder(this, CHANNEL_QUIET);
            b.setPriority(Notification.PRIORITY_MIN);
        } else {
            b = new Notification.Builder(this);
            b.setPriority(Notification.PRIORITY_MIN);
        }
        b.setContentTitle("Two-thumb launch is on");
        b.setContentText("Hold the phone sideways on the home screen and rest both thumbs on the two ends to open Game Space");
        b.setSmallIcon(android.R.drawable.ic_menu_view);
        b.setOngoing(true);
        b.setDefaults(0);
        b.setSound(null);
        b.setVibrate(null);
        b.setShowWhen(false);
        b.setLocalOnly(true);
        return b.build();
    }

    private void setStatus(String s) {
        if (s != null) baseStatus = s;
    }

    /** Kept for the gesture code, but the notification stays static so it is never re-posted after the user hides it. */
    private void setHint(String h) {
        hint = h == null ? "" : h;
    }

    private void publish() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFY_ID, buildNotification());
        } catch (Throwable t) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!isEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (streamThread == null || !streamThread.isAlive()) startStreamThread();
        // Keep a short one-shot alarm armed; if OriginOS kills the process (e.g. the user swipes
        // Game Space away from Recents) the pending alarm fires and restarts this service.
        try {
            TwoThumbBridge.scheduleWatchdog(this, 6000);
        } catch (Throwable t) {
        }
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        try {
            if (isEnabled(this)) {
                TwoThumbBridge.scheduleWatchdog(this, 700);
                Log.i(TAG, "task removed -> watchdog armed");
            }
        } catch (Throwable t) {
        }
    }

    // ------------------------------------------------------------------ Shizuku plumbing

    /** Reflection on Shizuku.newProcess (kept private by the SDK); the Shizuku service enforces its own permission. */
    private static Process shizukuProcess(String cmd) throws Exception {
        Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod("newProcess",
                String[].class, String[].class, String.class);
        m.setAccessible(true);
        return (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
    }

    private static boolean shizukuReady() {
        try {
            if (!rikka.shizuku.Shizuku.pingBinder()) return false;
            return rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Runs a command that exits by itself and returns its output. */
    private static String shizukuExec(String cmd) {
        try {
            Process p = shizukuProcess(cmd);
            StringBuilder sb = new StringBuilder();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            p.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            Log.w(TAG, "shizukuExec fail: " + t);
            return null;
        }
    }

    // ------------------------------------------------------------------ device discovery

    private static final class TouchDev {
        String path;
        String name;
        int maxX;
        int maxY;
        int score;
    }

    /**
     * Runs "getevent -pl" and collects the devices that expose ABS_MT_POSITION_X/Y.
     * getevent -p does not exit on its own, so the process is killed after the info has been read.
     */
    private TouchDev findTouchscreen() {
        Process proc;
        try {
            proc = shizukuProcess("getevent -pl 2>&1");
        } catch (Throwable t) {
            Log.w(TAG, "cannot start getevent -pl: " + t);
            return null;
        }
        final Process fp = proc;
        Thread killer = new Thread(new Runnable() {
            public void run() {
                try {
                    Thread.sleep(2500);
                } catch (InterruptedException e) {
                }
                try {
                    fp.destroy();
                } catch (Throwable t) {
                }
            }
        }, "GsTwoThumbKill");
        killer.setDaemon(true);
        killer.start();

        List<TouchDev> devs = new ArrayList<>();
        StringBuilder all = new StringBuilder();
        String curPath = null;
        StringBuilder block = new StringBuilder();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) {
                if (all.length() < 30000) all.append(line).append('\n');
                if (line.startsWith("add device")) {
                    if (curPath != null) addDev(devs, curPath, block.toString());
                    block.setLength(0);
                    int c = line.indexOf('/');
                    curPath = c >= 0 ? line.substring(c).trim() : null;
                } else {
                    block.append(line).append('\n');
                }
            }
        } catch (Throwable t) {
        }
        if (curPath != null) addDev(devs, curPath, block.toString());
        try {
            proc.destroy();
        } catch (Throwable t) {
        }

        if (devs.isEmpty()) {
            Log.w(TAG, "no touchscreen in getevent -pl output: " + preview(all.toString()));
            setStatus("no touchscreen visible (check Shizuku)");
            return null;
        }
        // Main display touchscreen = highest score (direct input + multitouch slots + name), then largest area.
        TouchDev best = null;
        for (TouchDev d : devs) {
            Log.i(TAG, "candidate " + d.path + " name=" + d.name + " maxX=" + d.maxX + " maxY=" + d.maxY + " score=" + d.score);
            if (best == null) {
                best = d;
                continue;
            }
            if (d.score != best.score) {
                if (d.score > best.score) best = d;
                continue;
            }
            long areaD = (long) d.maxX * d.maxY;
            long areaB = (long) best.maxX * best.maxY;
            if (areaD > areaB) best = d;
        }
        return best;
    }

    private static boolean looksLikeTouch(TouchDev d) {
        if (d.name == null) return false;
        String n = d.name.toLowerCase();
        return n.contains("touch") || n.contains("_ts") || n.endsWith("ts") || n.contains("tp")
                || n.contains("goodix") || n.contains("synaptics") || n.contains("novatek")
                || n.contains("focal") || n.contains("himax") || n.contains("cst");
    }

    private static void addDev(List<TouchDev> devs, String path, String block) {
        if (!block.contains("ABS (0003)")) return;
        // getevent -pl prints labels (ABS_MT_POSITION_X) while plain getevent prints hex codes (0035).
        boolean hasX = block.contains("ABS_MT_POSITION_X") || block.contains("0035");
        boolean hasY = block.contains("ABS_MT_POSITION_Y") || block.contains("0036");
        if (!hasX || !hasY) return;
        TouchDev d = new TouchDev();
        d.path = path;
        d.maxX = parseMax(block, "ABS_MT_POSITION_X", 0x35);
        d.maxY = parseMax(block, "ABS_MT_POSITION_Y", 0x36);
        Matcher nm = Pattern.compile("name:\\s*\"([^\"]*)\"").matcher(block);
        if (nm.find()) d.name = nm.group(1);
        int score = 0;
        if (block.contains("INPUT_PROP_DIRECT")) score += 4;
        if (block.contains("ABS_MT_SLOT")) score += 3;
        if (block.contains("ABS_MT_TRACKING_ID")) score += 1;
        if (d.name != null) {
            String n = d.name.toLowerCase();
            if (n.endsWith("_ts") || n.equals("vivo_ts") || n.contains("touch")) score += 2;
            if (n.contains("fp") || n.contains("finger")) score -= 3;
        }
        d.score = score;
        devs.add(d);
    }

    /** Parses "ABS_MT_POSITION_X : value 0, min 0, max 12599, fuzz ..." (or the 0035 hex form). */
    private static int parseMax(String block, String label, int codeHex) {
        try {
            String hex = String.format("%04x", codeHex);
            String[] lines = block.split("\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                boolean hit = (label != null && line.contains(label))
                        || line.contains(hex + "  :") || line.contains(hex + " :");
                if (!hit) continue;
                Matcher m = Pattern.compile("max\\s+(\\d+)").matcher(line);
                if (m.find()) return Integer.parseInt(m.group(1));
            }
        } catch (Throwable t) {
        }
        return 0;
    }

    // ------------------------------------------------------------------ stream reader

    private void startStreamThread() {
        if (streamThread != null && streamThread.isAlive()) return;
        stopRequested = false;
        streamThread = new Thread(new Runnable() {
            public void run() {
                monitorLoop();
            }
        }, "GsTwoThumbStream");
        streamThread.setDaemon(true);
        streamThread.start();
    }

    private void monitorLoop() {
        long lastWarn = 0;
        while (!stopRequested) {
            try {
                if (!shizukuReady()) {
                    setStatus("waiting for Shizuku");
                    maybeWarn(lastWarn, 15000, "waiting for Shizuku (not running or permission not granted)");
                    lastWarn = System.currentTimeMillis();
                    sleepQuiet(3000);
                    continue;
                }
                setStatus("finding touchscreen");
                TouchDev dev = findTouchscreen();
                if (dev == null) {
                    maybeWarn(lastWarn, 60000, "no touchscreen device visible through getevent");
                    lastWarn = System.currentTimeMillis();
                    sleepQuiet(8000);
                    continue;
                }
                maxX = dev.maxX > 0 ? dev.maxX : 1080;
                maxY = dev.maxY > 0 ? dev.maxY : 2400;
                Log.i(TAG, "reading " + dev.path + " name=" + dev.name + " maxX=" + maxX + " maxY=" + maxY);

                Process p = shizukuProcess("getevent " + dev.path + " 2>&1");
                streamProc = p;
                BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                resetBuf();
                setStatus("ready (" + dev.path.substring(dev.path.lastIndexOf('/') + 1) + ")");
                String line;
                while (!stopRequested && (line = r.readLine()) != null) {
                    try {
                        handleEventLine(line);
                    } catch (Throwable t) {
                    }
                }
                try {
                    p.waitFor();
                } catch (Throwable t) {
                }
                streamProc = null;
                if (!stopRequested) {
                    setStatus("stream ended, reconnecting");
                    maybeWarn(lastWarn, 15000, "getevent stream ended, restarting");
                    lastWarn = System.currentTimeMillis();
                }
            } catch (Throwable t) {
                if (!stopRequested) {
                    setStatus("stream error");
                    maybeWarn(lastWarn, 15000, "stream error: " + t);
                    lastWarn = System.currentTimeMillis();
                }
            }
            sleepQuiet(2000);
        }
    }

    private void maybeWarn(long last, long interval, String msg) {
        long now = System.currentTimeMillis();
        if (now - last >= interval) Log.w(TAG, msg);
    }

    private void sleepQuiet(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
        }
    }

    private static String preview(String s) {
        String t = s.replace("\n", "\\n");
        return t.length() > 300 ? t.substring(0, 300) : t;
    }

    // ------------------------------------------------------------------ multitouch parsing

    private static final int MAX_SLOTS = 10;
    private final int[] px = new int[MAX_SLOTS];
    private final int[] py = new int[MAX_SLOTS];
    private final boolean[] active = new boolean[MAX_SLOTS];
    private int curSlot;
    // protocol A (no slots): positions collected between SYN_MT_REPORT / SYN_REPORT
    private int paX = -1, paY = -1;
    private final List<int[]> protoAContacts = new ArrayList<>();
    private boolean protoA;

    private void resetBuf() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            active[i] = false;
            px[i] = -1;
            py[i] = -1;
        }
        curSlot = 0;
        paX = -1;
        paY = -1;
        protoAContacts.clear();
        protoA = false;
    }

    private void handleEventLine(String line) {
        if (!loggedFirstEvent && line != null && line.trim().length() > 0) {
            loggedFirstEvent = true;
            Log.i(TAG, "first event line: " + line.trim() + " (maxX=" + maxX + " maxY=" + maxY + ")");
        }
        eventCount++;
        String t = line.trim();
        if (t.isEmpty()) return;
        int colon = t.indexOf(':');
        if (colon >= 0) t = t.substring(colon + 1).trim();
        String[] p = t.split("\\s+");
        if (p.length != 3) return;
        int type, code, value;
        try {
            type = Integer.parseInt(p[0], 16);
            code = Integer.parseInt(p[1], 16);
            value = (int) Long.parseLong(p[2], 16);
        } catch (Throwable ex) {
            return;
        }
        if (type == 3) { // EV_ABS
            if (code == ABS_MT_SLOT) {
                if (value >= 0 && value < MAX_SLOTS) curSlot = value;
            } else if (code == ABS_MT_TRACKING_ID) {
                if (value == -1) {
                    active[curSlot] = false;
                    px[curSlot] = -1;
                    py[curSlot] = -1;
                } else {
                    active[curSlot] = true;
                }
            } else if (code == ABS_MT_POSITION_X) {
                px[curSlot] = value;
                paX = value;
            } else if (code == ABS_MT_POSITION_Y) {
                py[curSlot] = value;
                paY = value;
            }
        } else if (type == 0 && code == SYN_MT_REPORT) {
            protoA = true;
            if (paX >= 0 && paY >= 0) {
                protoAContacts.add(new int[]{paX, paY});
                paX = -1;
                paY = -1;
            }
        } else if (type == 0 && code == 0) { // EV_SYN / SYN_REPORT
            if (protoA) {
                evaluateProtoA();
            } else {
                evaluateSlots();
            }
        }
    }

    private void evaluateProtoA() {
        int n = protoAContacts.size();
        int[] xs = new int[n];
        int[] ys = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = protoAContacts.get(i)[0];
            ys[i] = protoAContacts.get(i)[1];
        }
        protoAContacts.clear();
        evaluateContacts(xs, ys, n);
    }

    private void evaluateSlots() {
        int[] xs = new int[MAX_SLOTS];
        int[] ys = new int[MAX_SLOTS];
        int n = 0;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!active[i] || px[i] < 0 || py[i] < 0) continue;
            xs[n] = px[i];
            ys[n] = py[i];
            n++;
        }
        evaluateContacts(xs, ys, n);
    }

    private void evaluateContacts(int[] xs, int[] ys, int count) {
        int minA = Integer.MAX_VALUE, maxA = Integer.MIN_VALUE;
        boolean longIsY = maxY >= maxX;
        int longMax = longIsY ? maxY : maxX;
        for (int i = 0; i < count; i++) {
            int a = longIsY ? ys[i] : xs[i];
            if (a < minA) minA = a;
            if (a > maxA) maxA = a;
        }
        boolean atEnds = false;
        if (count >= 2 && longMax > 0) {
            atEnds = minA <= (int) (longMax * 0.34) && maxA >= (int) (longMax * 0.66);
        }
        boolean landscape = physicalLandscape || configLandscape();
        long now = System.currentTimeMillis();
        if (atEnds && landscape) {
            if (!endsLatched) {
                endsLatched = true;
                holdStart = now;
                setHint(" · 2 thumbs at ends");
                Log.i(TAG, "ends latched: minA=" + minA + " maxA=" + maxA + " longMax=" + longMax + " count=" + count + " events=" + eventCount);
                handler.removeCallbacks(holdRunnable);
                handler.postDelayed(holdRunnable, HOLD_MS);
            }
        } else {
            if (endsLatched) {
                endsLatched = false;
                holdStart = 0;
                handler.removeCallbacks(holdRunnable);
                if (fired) setHint("");
                else setHint(atEnds ? " · 2 thumbs — tilt phone sideways" : "");
            }
            if (!atEnds) fired = false;
        }
    }

    private boolean configLandscape() {
        try {
            android.content.res.Configuration cfg = getResources().getConfiguration();
            return cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        } catch (Throwable t) {
            return false;
        }
    }

    private void onGesture() {
        handler.post(new Runnable() {
            public void run() {
                boolean ok;
                try {
                    ok = isLauncherForeground();
                } catch (Throwable t) {
                    ok = false;
                }
                if (!ok) {
                    Log.i(TAG, "two-thumb held, but launcher is not in the foreground -> ignored");
                    setHint(" · ignored: not on home screen");
                    return;
                }
                Log.i(TAG, "two-thumb gesture detected on launcher -> opening Game Space");
                setHint(" · opening");
                launchGameSpace();
            }
        });
    }

    // ------------------------------------------------------------------ foreground check

    private String launcherPackage() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = getPackageManager().resolveActivity(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) return ri.activityInfo.packageName;
        } catch (Throwable t) {
        }
        return null;
    }

    private boolean hasUsagePermission() {
        try {
            android.app.AppOpsManager ops = (android.app.AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.unsafeCheckOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), getPackageName());
            return mode == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean isLauncherForeground() {
        String lp = launcherPackage();
        String top = null;
        if (hasUsagePermission()) {
            try {
                UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
                if (usm != null) {
                    long now = System.currentTimeMillis();
                    UsageEvents ev = usm.queryEvents(now - 3600000L, now);
                    if (ev != null) {
                        UsageEvents.Event e = new UsageEvents.Event();
                        long topTs = 0;
                        while (ev.getNextEvent(e)) {
                            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                                if (e.getTimeStamp() >= topTs) {
                                    topTs = e.getTimeStamp();
                                    top = e.getPackageName();
                                }
                            }
                        }
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "usage stats fail: " + t);
            }
        }
        if (top == null) {
            // Fallback through Shizuku: ask window manager for the focused window.
            String out = shizukuExec("dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp' | head -3");
            if (out != null) {
                Matcher m = Pattern.compile("(?:mCurrentFocus|mFocusedApp)[^}]*?([A-Za-z0-9_.]+)/").matcher(out);
                if (m.find()) top = m.group(1);
            }
        }
        if (top == null) {
            Log.i(TAG, "foreground unknown -> treating as not launcher");
            return false;
        }
        if (lp != null && top.equals(lp)) return true;
        String lower = top.toLowerCase();
        return lower.contains("launcher") || lower.contains("home");
    }

    private void launchGameSpace() {
        try {
            Intent i = new Intent();
            i.setComponent(new android.content.ComponentName(getPackageName(), "com.vivo.gamespace.ui.splash.GameSpaceSplashActivity"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            i.putExtra("gs_two_thumb", true);
            startActivity(i);
        } catch (Throwable t) {
            Log.e(TAG, "launch fail", t);
        }
    }

    @Override
    public void onDestroy() {
        stopRequested = true;
        try {
            if (isEnabled(this)) TwoThumbBridge.scheduleWatchdog(this, 700);
            else TwoThumbBridge.cancelWatchdog(this);
        } catch (Throwable t) {
        }
        try {
            if (sensorManager != null) sensorManager.unregisterListener(gravityListener);
        } catch (Throwable t) {
        }
        try {
            if (streamProc != null) streamProc.destroy();
        } catch (Throwable t) {
        }
        super.onDestroy();
    }
}
