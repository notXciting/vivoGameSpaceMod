package com.gamespace.helper;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Makes the "two-thumb launch needs permissions" note on Settings -> Launch clickable.
 *
 * The note view (id gs_gesture_note) is added to res/layout{,-v22}/gs_home_setting_startup.xml.
 * Tapping it lists the three permissions the gesture needs and opens the matching system page:
 *  - Floating window  -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION (this app)
 *  - Autostart        -> vivo Permission Manager / i Manager activities (falls back to app details)
 *  - Background power -> battery optimisation / vivo manager pages (falls back to app details)
 */
public final class GesturePermsBridge {
    private static final String TAG = "GsGesturePerms";
    private static final int SHIZUKU_PERM_CODE = 4245;

    private static final String[] AUTO_START = {
            "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure/com.iqoo.secure.safeguard.PurviewTabActivity",
            "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.PurviewTabActivity",
            "com.iqoo.secure/com.iqoo.secure.safeguard.SafeguardMainActivity"
    };

    private static final String[] BG_POWER = {
            "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.BgPowerActivity",
            "com.iqoo.secure/com.iqoo.secure.safeguard.BatteryActivity",
            "com.iqoo.secure/com.iqoo.secure.safeguard.PurviewTabActivity",
            "com.android.settings/com.android.settings.Settings$HighPowerApplicationsActivity"
    };

    private GesturePermsBridge() {
    }

    /** Called from StartupView's constructor with the inflated StartupView. */
    public static void attach(View root) {
        try {
            if (root == null) return;
            Context ctx = root.getContext();
            if (ctx == null) return;
            int id = root.getResources().getIdentifier("gs_gesture_note", "id", ctx.getPackageName());
            if (id == 0) return;
            View note = root.findViewById(id);
            if (note == null) return;
            note.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        showMenu(v.getContext());
                    } catch (Throwable t) {
                        android.util.Log.w(TAG, "click: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            android.util.Log.w(TAG, "attach: " + t);
        }
    }

    private static boolean canOverlay(Context app) {
        try {
            if (Build.VERSION.SDK_INT >= 23) return Settings.canDrawOverlays(app);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void showMenu(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        boolean overlay = canOverlay(app);
        String[] items = {
                "Floating window  ·  " + (overlay ? "allowed" : "not allowed"),
                "Autostart  ·  open the app autostart list",
                "Background power usage  ·  allow this app"
        };
        try {
            AlertDialog d = new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Two-thumb launch permissions")
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            if (which == 0) openOverlay(ctx, app);
                            else if (which == 1) openAutoStart(ctx, app);
                            else openBgPower(ctx, app);
                        }
                    })
                    .setNegativeButton("Close", null)
                    .create();
            d.show();
        } catch (Throwable t) {
            android.util.Log.w(TAG, "dialog: " + t);
        }
    }

    private static void openOverlay(Context ctx, Context app) {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + app.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return;
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "overlay intent: " + t);
        }
        openAppDetails(ctx, app);
    }

    private static void openAutoStart(Context ctx, Context app) {
        if (tryOpen(ctx, app, AUTO_START, "Autostart")) return;
        openAppDetails(ctx, app);
    }

    private static void openBgPower(Context ctx, Context app) {
        if (tryOpen(ctx, app, BG_POWER, "Background power usage")) return;
        try {
            Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable t) {
            android.util.Log.w(TAG, "battery list: " + t);
        }
        openAppDetails(ctx, app);
    }

    /** Tries each candidate activity directly, then through Shizuku (shell), then gives up. */
    private static boolean tryOpen(Context ctx, Context app, String[] comps, String what) {
        for (String comp : comps) {
            String pkg = comp.substring(0, comp.indexOf('/'));
            String cls = comp.substring(comp.indexOf('/') + 1);
            if (cls.startsWith(".")) cls = pkg + cls;
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(pkg, cls));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return true;
            } catch (Throwable t) {
                android.util.Log.d(TAG, "direct " + comp + ": " + t);
            }
        }
        // Shizuku shell can open some pages that reject third-party callers.
        if (shizukuReady(app)) {
            for (String comp : comps) {
                String pkg = comp.substring(0, comp.indexOf('/'));
                String cls = comp.substring(comp.indexOf('/') + 1);
                if (cls.startsWith(".")) cls = pkg + cls;
                String out = sh("am start -n " + pkg + "/" + cls);
                if (out != null && out.indexOf("Error") < 0 && out.indexOf("Exception") < 0) {
                    return true;
                }
            }
        }
        try {
            Toast.makeText(ctx, "Could not open the " + what + " page - opening App info instead",
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
        }
        return false;
    }

    private static void openAppDetails(Context ctx, Context app) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + app.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) {
            android.util.Log.w(TAG, "app details: " + t);
        }
    }

    // ------------------------------------------------------------- Shizuku plumbing

    private static boolean shizukuReady(Context app) {
        try {
            if (!rikka.shizuku.Shizuku.pingBinder()) return false;
            if (rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return true;
            }
            try {
                rikka.shizuku.Shizuku.requestPermission(SHIZUKU_PERM_CODE);
            } catch (Throwable ignored) {
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String sh(String cmd) {
        try {
            Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod("newProcess",
                    String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            StringBuilder sb = new StringBuilder();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            BufferedReader e = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            while ((line = e.readLine()) != null) sb.append(line).append('\n');
            p.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            android.util.Log.w(TAG, "sh fail: " + t);
            return null;
        }
    }
}
