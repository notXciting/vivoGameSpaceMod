package com.gamespace.helper;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Implements Game Space's "Hide app icon" / "Show app icon" actions.
 *
 * The original code (PackageDisableManager.c / .f) calls PackageManager.setApplicationEnabledSetting(),
 * which needs CHANGE_COMPONENT_ENABLED_STATE (a signature permission the re-signed app does not have),
 * so it silently failed. Here we try the direct call first and otherwise run the same operation through
 * Shizuku (pm disable-user / pm enable), updating the vivo_game_disable_list secure setting as well.
 */
public final class HideAppBridge {
    private static final String TAG = "GsHideApp";
    private static final String SECURE_KEY = "vivo_game_disable_list";
    private static final int SHIZUKU_PERM_CODE = 4242;

    private HideAppBridge() {
    }

    public static boolean hide(String pkg) {
        return set(pkg, true);
    }

    public static boolean show(String pkg) {
        return set(pkg, false);
    }

    private static boolean requestedOnce;

    /** Called when the Manage apps screen opens: if Shizuku is running but we are not authorized yet,
     *  ask for the permission now so the dialog appears instead of waiting for the first toggle. */
    public static void promptPermissionIfNeeded() {
        try {
            if (!rikka.shizuku.Shizuku.pingBinder()) return;
            if (rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return;
            if (requestedOnce) return;
            requestedOnce = true;
            rikka.shizuku.Shizuku.requestPermission(SHIZUKU_PERM_CODE);
        } catch (Throwable t) {
            android.util.Log.w(TAG, "promptPermissionIfNeeded: " + t);
        }
    }

    public static boolean isShizukuRunning() {
        try {
            return rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isDisabled(Context ctx, String pkg) {
        try {
            int state = ctx.getPackageManager().getApplicationEnabledSetting(pkg);
            return state != PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    && state != PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean set(String pkg, boolean hide) {
        Context ctx = AppCtx.get();
        if (ctx == null || pkg == null || pkg.isEmpty()) return false;

        // 1) Direct call - works only when CHANGE_COMPONENT_ENABLED_STATE was granted (original system app).
        try {
            int state = hide ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                    : PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
            ctx.getPackageManager().setApplicationEnabledSetting(pkg, state, PackageManager.DONT_KILL_APP);
            updateVivoListDirect(ctx, pkg, hide);
            if (isDisabled(ctx, pkg) == hide) {
                notifyListeners(pkg, hide);
                return true;
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "direct " + (hide ? "hide" : "show") + " denied: " + t);
        }

        // 2) Shizuku shell (pm disable-user / pm enable)
        if (!shizukuReady(ctx)) return false;
        String cmd = hide ? ("pm disable-user --user 0 " + pkg) : ("pm enable " + pkg);
        String out = sh(cmd);
        if (out == null) {
            toast(ctx, "Shizuku command failed for " + pkg);
            return false;
        }
        boolean ok = isDisabled(ctx, pkg) == hide;
        updateVivoListShizuku(pkg, hide);
        if (ok) notifyListeners(pkg, hide);
        if (!ok) {
            toast(ctx, "Could not " + (hide ? "hide" : "show") + " " + pkg + ": " + out.trim());
        } else {
            toast(ctx, hide ? "Icon hidden (re-enable from the same menu if needed)" : "Icon shown again");
        }
        return ok;
    }

    private static void toast(Context ctx, final String msg) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
        }
    }

    /** Tells Game Space's own listeners (cards, menus) that an app was disabled/enabled. */
    private static void notifyListeners(String pkg, boolean disabled) {
        try {
            Class<?> pdm = Class.forName("com.vivo.game.core.disable.PackageDisableManager");
            pdm.getMethod("a", String.class, boolean.class).invoke(null, pkg, disabled);
        } catch (Throwable t) {
            android.util.Log.w(TAG, "notify listeners failed: " + t);
        }
    }

    /** vivo bookkeeping: the original app writes {"pkg":"1"} into Settings.Secure "vivo_game_disable_list". */
    private static void updateVivoListDirect(Context ctx, String pkg, boolean hide) {
        try {
            String cur = Settings.Secure.getString(ctx.getContentResolver(), SECURE_KEY);
            JSONObject o = (cur == null || cur.isEmpty()) ? new JSONObject() : new JSONObject(cur);
            if (hide) o.put(pkg, "1"); else o.remove(pkg);
            Settings.Secure.putString(ctx.getContentResolver(), SECURE_KEY, o.toString());
        } catch (Throwable t) {
            android.util.Log.w(TAG, "direct secure list write denied: " + t);
        }
    }

    private static void updateVivoListShizuku(String pkg, boolean hide) {
        try {
            String cur = sh("settings get secure " + SECURE_KEY);
            JSONObject o;
            try {
                o = new JSONObject(cur == null ? "" : cur.trim());
            } catch (Throwable t) {
                o = new JSONObject();
            }
            if (hide) o.put(pkg, "1"); else o.remove(pkg);
            String json = o.toString();
            if (json.indexOf('\'') >= 0) return;
            sh("settings put secure " + SECURE_KEY + " '" + json + "'");
        } catch (Throwable t) {
            android.util.Log.w(TAG, "shizuku secure list write failed: " + t);
        }
    }

    // ------------------------------------------------------------------ Shizuku plumbing

    private static boolean shizukuReady(Context ctx) {
        boolean alive;
        try {
            alive = rikka.shizuku.Shizuku.pingBinder();
        } catch (Throwable t) {
            alive = false;
        }
        if (!alive) {
            toast(ctx, "Hiding an app icon needs Shizuku. Start Shizuku (or run: adb shell pm disable-user --user 0 <package>) and try again.");
            return false;
        }
        int granted;
        try {
            granted = rikka.shizuku.Shizuku.checkSelfPermission();
        } catch (Throwable t) {
            granted = -1;
        }
        if (granted != PackageManager.PERMISSION_GRANTED) {
            try {
                rikka.shizuku.Shizuku.requestPermission(SHIZUKU_PERM_CODE);
            } catch (Throwable t) {
                android.util.Log.w(TAG, "requestPermission failed: " + t);
            }
            toast(ctx, "Please allow Game Space in the Shizuku prompt, then try again.");
            return false;
        }
        return true;
    }

    /** Runs a shell command through Shizuku; returns the combined output, or null on failure. */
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
            int code = p.waitFor();
            if (code != 0) {
                android.util.Log.w(TAG, "sh exit " + code + " for " + cmd + ": " + sb);
                return null;
            }
            return sb.toString();
        } catch (Throwable t) {
            android.util.Log.e(TAG, "sh fail: " + cmd, t);
            return null;
        }
    }
}
