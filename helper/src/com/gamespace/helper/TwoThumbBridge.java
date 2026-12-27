package com.gamespace.helper;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;
import android.widget.Toast;

/**
 * Hooks the Game Space "Launch with a two-thumb press" switch to the local gesture service.
 * The service reads the touch stream through Shizuku (no overlay windows), so turning it on only
 * needs Shizuku running with the Game Space permission granted.
 */
public final class TwoThumbBridge {
    private static final int SHIZUKU_PERM_CODE = 4244;
    private static final int WATCHDOG_REQUEST = 4245;
    public static final String ACTION_WATCHDOG = "com.gamespace.helper.action.TWOTHUMB_WATCHDOG";

    private TwoThumbBridge() {
    }

    /** Current state of our service; called from patched GSSwitchManager.f() so the switch shows the real state. */
    public static boolean isEnabled() {
        try {
            Context c = AppCtx.get();
            return c != null && TwoThumbService.isEnabled(c);
        } catch (Throwable t) {
            return false;
        }
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(TwoThumbService.PREFS, Context.MODE_PRIVATE);
    }

    private static boolean binderAlive() {
        try {
            return rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean permissionGranted() {
        try {
            return rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void set(Context ctx, boolean on) {
        if (ctx == null) return;
        try {
            Context app = ctx.getApplicationContext();
            if (on) {
                if (!binderAlive()) {
                    TwoThumbService.setEnabled(app, false);
                    Toast.makeText(app, "Two-thumb launch needs Shizuku. Start Shizuku, then turn this on again.", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!permissionGranted()) {
                    try {
                        rikka.shizuku.Shizuku.requestPermission(SHIZUKU_PERM_CODE);
                    } catch (Throwable t) {
                    }
                    Toast.makeText(app, "Allow Game Space in the Shizuku prompt, then turn two-thumb launch on again.", Toast.LENGTH_LONG).show();
                    return;
                }
                enableAndStart(app);
                Toast.makeText(app, "Two-thumb launch on. On the home screen, hold the phone sideways and rest both thumbs on the two ends for 0.6 s.", Toast.LENGTH_LONG).show();
            } else {
                TwoThumbService.setEnabled(app, false);
                cancelWatchdog(app);
                app.stopService(new Intent(app, TwoThumbService.class));
            }
        } catch (Throwable t) {
            android.util.Log.e("GsTwoThumb", "bridge set fail", t);
        }
    }

    /** Arms a one-shot alarm that will wake the service again if the process is killed. */
    public static void scheduleWatchdog(Context c, long delayMs) {
        try {
            Context app = c.getApplicationContext();
            Intent i = new Intent(app, TwoThumbRestartReceiver.class);
            i.setAction(ACTION_WATCHDOG);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(app, WATCHDOG_REQUEST, i, flags);
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            long at = SystemClock.elapsedRealtime() + Math.max(500L, delayMs);
            boolean exact = true;
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    exact = am.canScheduleExactAlarms();
                } catch (Throwable t) {
                    exact = false;
                }
            }
            if (exact) {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
                    return;
                } catch (Throwable t) {
                }
            }
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        } catch (Throwable t) {
            android.util.Log.w("GsTwoThumb", "scheduleWatchdog fail: " + t);
        }
    }

    public static void cancelWatchdog(Context c) {
        try {
            Context app = c.getApplicationContext();
            Intent i = new Intent(app, TwoThumbRestartReceiver.class);
            i.setAction(ACTION_WATCHDOG);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(app, WATCHDOG_REQUEST, i, flags);
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.cancel(pi);
        } catch (Throwable t) {
        }
    }

    private static void enableAndStart(Context app) {
        TwoThumbService.setEnabled(app, true);
        try {
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(new Intent(app, TwoThumbService.class));
            else app.startService(new Intent(app, TwoThumbService.class));
        } catch (Throwable t) {
            android.util.Log.e("GsTwoThumb", "start service fail", t);
        }
        scheduleWatchdog(app, 6000);
    }

    /** Called from the activity hook on every resume: restarts the stream if it was enabled but Shizuku was not ready. */
    public static void onResume() {
        try {
            Context app = AppCtx.get();
            if (app == null) return;
            if (!TwoThumbService.isEnabled(app)) return;
            if (!binderAlive() || !permissionGranted()) return;
            try {
                if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(new Intent(app, TwoThumbService.class));
                else app.startService(new Intent(app, TwoThumbService.class));
            } catch (Throwable t) {
            }
            scheduleWatchdog(app, 6000);
        } catch (Throwable t) {
            android.util.Log.e("GsTwoThumb", "resume fail", t);
        }
    }
}
