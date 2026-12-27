package com.gamespace.helper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/**
 * Watchdog receiver for the two-thumb launch service.
 *
 * OriginOS kills the app's process when the user swipes Game Space away from Recents, which also
 * stops the foreground service. The service keeps a short repeating alarm armed here; when the
 * process is killed the pending alarm still fires and this receiver starts the service again
 * (the app is on the device-idle whitelist, so a foreground-service start from the alarm is
 * allowed). Also restarts the service after a reboot.
 */
public class TwoThumbRestartReceiver extends BroadcastReceiver {
    private static final String TAG = "GsTwoThumb";

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (context == null) return;
            String action = intent == null ? null : intent.getAction();
            boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(action)
                    || "android.intent.action.QUICKBOOT_POWERON".equals(action)
                    || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
            if (!TwoThumbService.isEnabled(context)) return;
            Context app = context.getApplicationContext();
            Intent svc = new Intent(app, TwoThumbService.class);
            try {
                if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(svc);
                else app.startService(svc);
                Log.i(TAG, "watchdog restart requested (" + action + ")");
            } catch (Throwable t) {
                Log.w(TAG, "foreground start failed: " + t);
                try {
                    app.startService(svc);
                } catch (Throwable t2) {
                    Log.w(TAG, "startService failed: " + t2);
                    // try again a little later
                    TwoThumbBridge.scheduleWatchdog(app, 5000);
                }
            }
            if (boot) {
                TwoThumbBridge.scheduleWatchdog(app, 3000);
            }
        } catch (Throwable t) {
            Log.w(TAG, "receiver fail: " + t);
        }
    }
}
