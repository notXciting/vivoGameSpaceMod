package com.gamespace.helper;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Replaces the Game Center server game list ("clientRequest/space/getGameList") with a local list
 * built from the installed apps the user selected in "Apps in Game Space".
 * The produced JSON has the same shape the original GameSpaceGameItemParser expects.
 */
public final class LocalGameList {
    private static final String TAG = "GsLocalList";

    private LocalGameList() {
    }

    private static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.unsafeCheckOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    private static final class UseInfo {
        long totalMs;
        long lastUsed;
    }

    private static Map<String, UseInfo> usage(Context c) {
        Map<String, UseInfo> map = new HashMap<>();
        if (!hasUsageAccess(c)) return map;
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return map;
            Map<String, UsageStats> stats = usm.queryAndAggregateUsageStats(0L, System.currentTimeMillis());
            if (stats == null) return map;
            for (Map.Entry<String, UsageStats> e : stats.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                UseInfo u = new UseInfo();
                u.totalMs = e.getValue().getTotalTimeInForeground();
                u.lastUsed = e.getValue().getLastTimeUsed();
                map.put(e.getKey(), u);
            }
        } catch (Throwable t) {
            Log.e(TAG, "usage fail", t);
        }
        return map;
    }

    private static String iconPath(Context c, String pkg) {
        try {
            File dir = new File(c.getCacheDir(), "gs_icons");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, pkg + ".png");
            if (f.exists() && f.length() > 0) return "file://" + f.getAbsolutePath();
            Drawable d = c.getPackageManager().getApplicationIcon(pkg);
            Bitmap bmp = null;
            if (d instanceof BitmapDrawable) {
                bmp = ((BitmapDrawable) d).getBitmap();
            }
            if (bmp == null) {
                int w = Math.max(1, d.getIntrinsicWidth());
                int h = Math.max(1, d.getIntrinsicHeight());
                if (w > 256) w = 256;
                if (h > 256) h = 256;
                bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                d.setBounds(0, 0, w, h);
                d.draw(canvas);
            }
            FileOutputStream fos = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.close();
            return "file://" + f.getAbsolutePath();
        } catch (Throwable t) {
            Log.e(TAG, "icon fail " + pkg, t);
            return "";
        }
    }

    public static String buildJson(Context c) {
        try {
            Set<String> included = AppsStore.included(c);
            List<AppsStore.AppEntry> apps = AppsStore.launchableApps(c);
            final Map<String, UseInfo> use = usage(c);
            final Map<String, String> labels = new HashMap<>();
            List<AppsStore.AppEntry> chosen = new ArrayList<>();
            for (AppsStore.AppEntry e : apps) {
                labels.put(e.pkg, e.label);
                if (included.contains(e.pkg)) chosen.add(e);
            }
            java.util.Collections.sort(chosen, new Comparator<AppsStore.AppEntry>() {
                public int compare(AppsStore.AppEntry a, AppsStore.AppEntry b) {
                    UseInfo ua = use.get(a.pkg);
                    UseInfo ub = use.get(b.pkg);
                    long la = ua == null ? 0 : ua.lastUsed;
                    long lb = ub == null ? 0 : ub.lastUsed;
                    if (la != lb) return lb < la ? -1 : 1;
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
            JSONArray arr = new JSONArray();
            for (AppsStore.AppEntry e : chosen) {
                JSONObject o = new JSONObject();
                o.put("pkgName", e.pkg);
                o.put("name", e.label);
                o.put("title", e.label);
                o.put("gameName", e.label);
                o.put("icon", iconPath(c, e.pkg));
                try {
                    android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(e.pkg, 0);
                    long vc = android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
                    o.put("versionCode", vc);
                    o.put("versonCode", vc);
                    o.put("versionName", pi.versionName == null ? "" : pi.versionName);
                    o.put("versonName", pi.versionName == null ? "" : pi.versionName);
                } catch (Throwable t) {
                }
                o.put("status", 4);
                o.put("first_pub", 0);
                o.put("from", "local");
                UseInfo u = use.get(e.pkg);
                long secs = u == null ? 0 : u.totalMs / 1000L;
                o.put("totalUsedSeconds", secs);
                arr.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("result", true);
            root.put("code", 0);
            root.put("msg", arr);
            return root.toString();
        } catch (Throwable t) {
            Log.e(TAG, "buildJson fail", t);
            return "{\"result\":true,\"code\":0,\"msg\":[]}";
        }
    }

    /**
     * Reads the parsed GameItem list: for every package installed on this phone, marks the item
     * and its DownloadModel as installed (status 4) so the card shows the Launch button instead of
     * "Install" / "not on this device".
     */
    private static void markInstalled(Context ctx, Object entity) {
        try {
            Object listObj = entity.getClass().getMethod("getItemList").invoke(entity);
            if (!(listObj instanceof java.util.List)) return;
            java.util.List<?> items = (java.util.List<?>) listObj;
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            for (Object item : items) {
                try {
                    Object pkgObj = item.getClass().getMethod("getPackageName").invoke(item);
                    if (!(pkgObj instanceof String) || ((String) pkgObj).isEmpty()) continue;
                    String pkg = (String) pkgObj;
                    boolean installed;
                    try {
                        pm.getPackageInfo(pkg, 0);
                        installed = true;
                    } catch (Throwable t) {
                        installed = false;
                    }
                    if (!installed) continue;
                    try {
                        item.getClass().getMethod("setStatus", int.class).invoke(item, 4);
                    } catch (Throwable t) {
                    }
                    try {
                        Object dm = item.getClass().getMethod("getDownloadModel").invoke(item);
                        if (dm != null) {
                            dm.getClass().getMethod("setStatus", int.class).invoke(dm, 4);
                        }
                    } catch (Throwable t) {
                    }
                } catch (Throwable t) {
                }
            }
            Log.i(TAG, "markInstalled done for " + items.size() + " items");
        } catch (Throwable t) {
            Log.e(TAG, "markInstalled fail", t);
        }
    }

    /**
     * Teaches the original app's PackageInfoManager which packages are installed on this phone,
     * and removes stale Game Center / GameCube rows from its game database so they never show
     * up as games in Game Space.
     */
    private static void prepareVivoState(Context ctx) {
        try {
            Class<?> pim = Class.forName("com.vivo.game.core.PackageInfoManager");
            java.lang.reflect.Field mapField = pim.getField("c");
            Object raw = mapField.get(null);
            if (raw instanceof java.util.concurrent.ConcurrentHashMap) {
                @SuppressWarnings("unchecked")
                java.util.concurrent.ConcurrentHashMap<String, Object> map =
                        (java.util.concurrent.ConcurrentHashMap<String, Object>) raw;
                Class<?> appInfoCls = Class.forName("com.vivo.game.core.data.AppInfo");
                java.lang.reflect.Constructor<?> ctor = appInfoCls.getConstructor(android.content.pm.PackageInfo.class);
                android.content.pm.PackageManager pm = ctx.getPackageManager();
                int added = 0;
                java.util.List<android.content.pm.ApplicationInfo> installed;
                try {
                    installed = pm.getInstalledApplications(0x00000200 /* MATCH_DISABLED_COMPONENTS */);
                } catch (Throwable t) {
                    installed = pm.getInstalledApplications(0);
                }
                for (android.content.pm.ApplicationInfo ai : installed) {
                    try {
                        android.content.pm.PackageInfo pi = pm.getPackageInfo(ai.packageName, 0x00000200);
                        map.put(ai.packageName, ctor.newInstance(pi));
                        added++;
                    } catch (Throwable t) {
                    }
                }
                Log.i(TAG, "PackageInfoManager populated with " + added + " packages");
            }
        } catch (Throwable t) {
            Log.e(TAG, "populate PackageInfoManager fail", t);
        }
        try {
            Class<?> presenter = Class.forName("com.vivo.game.db.game.GameItemPresenter");
            Object wrapper = presenter.getField("b").get(null);
            if (wrapper != null) {
                Method del = wrapper.getClass().getMethod("o", String.class);
                for (String pkg : new String[]{"com.vivo.game", "com.vivo.gamecube"}) {
                    try {
                        del.invoke(wrapper, pkg);
                        Log.i(TAG, "deleted stale db row " + pkg);
                    } catch (Throwable t) {
                    }
                }
                try {
                    java.lang.reflect.Field scopeField = Class.forName("com.vivo.db.wrapper.AbsDaoWrapper").getField("b");
                    Object scope = scopeField.get(wrapper);
                    if (scope != null) {
                        scope.getClass().getMethod("clear").invoke(scope);
                        Log.i(TAG, "cleared dao identity cache");
                    }
                } catch (Throwable t) {
                    Log.e(TAG, "dao cache clear fail", t);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "db cleanup fail", t);
        }
    }

    /**
     * Called from the patched GameInfoNao.a(): parses the local JSON with the original
     * GameSpaceGameItemParser and delivers the result to the original IDataLoadListener on the main thread.
     */
    public static void deliver(Context ctx, final Object listener) {
        try {
            UiHook.install(ctx);
            prepareVivoState(ctx);
            String json = buildJson(ctx);
            Log.i(TAG, "deliver local list, json length=" + json.length());
            Class<?> parserCls = Class.forName("com.vivo.gamespace.parser.GameSpaceGameItemParser");
            Object parser = parserCls.getConstructor(Context.class).newInstance(ctx);
            Method parse = parserCls.getMethod("a", String.class);
            final Object entity = parse.invoke(parser, json);
            markInstalled(ctx, entity);
            Class<?> iface = Class.forName("com.vivo.gamespace.network.loader.IDataLoadListener");
            Class<?> entityCls = Class.forName("com.vivo.gamespace.bean.GSParsedEntity");
            final Method z0 = iface.getMethod("z0", entityCls);
            z0.setAccessible(true);
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                public void run() {
                    try {
                        z0.invoke(listener, entity);
                    } catch (Throwable t) {
                        Log.e(TAG, "listener z0 fail", t);
                    }
                }
            });
        } catch (Throwable t) {
            Log.e(TAG, "deliver fail", t);
        }
    }
}
