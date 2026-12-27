package com.gamespace.helper;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Stores which apps the user wants shown in Game Space (the original app had a server-side whitelist). */
public final class AppsStore {
    private static final String PREFS = "gs_apps_prefs";
    private static final String KEY_INCLUDED = "included";

    public static final class AppEntry {
        public final String pkg;
        public final String label;

        AppEntry(String pkg, String label) {
            this.pkg = pkg;
            this.label = label;
        }
    }

    private AppsStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** All launchable apps except this Game Space package (deduped by package, sorted by label).
     *  Includes apps whose icon was hidden with "Hide app icon" (disabled packages) so they can be
     *  shown again from Game Space. */
    public static List<AppEntry> launchableApps(Context c) {
        List<AppEntry> out = new ArrayList<>();
        try {
            PackageManager pm = c.getPackageManager();
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> ris;
            try {
                ris = pm.queryIntentActivities(intent, 0x00000200 /* MATCH_DISABLED_COMPONENTS */);
            } catch (Throwable t) {
                ris = pm.queryIntentActivities(intent, 0);
            }
            Set<String> seen = new HashSet<>();
            String self = c.getPackageName();
            for (ResolveInfo ri : ris) {
                if (ri.activityInfo == null || ri.activityInfo.applicationInfo == null) continue;
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                String pkg = ai.packageName;
                if (pkg == null || pkg.equals(self) || seen.contains(pkg)) continue;
                if (isExcluded(pkg)) continue;
                seen.add(pkg);
                CharSequence cs;
                try {
                    cs = pm.getApplicationLabel(ai);
                } catch (Throwable t) {
                    cs = pkg;
                }
                out.add(new AppEntry(pkg, cs == null ? pkg : cs.toString()));
            }
        } catch (Throwable t) {
            // ignore
        }
        Collections.sort(out, new Comparator<AppEntry>() {
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    /** Original Game Center / GameCube packages are never shown inside Game Space. */
    public static boolean isExcluded(String pkg) {
        if (pkg == null) return true;
        return pkg.equals("com.vivo.game") || pkg.equals("com.vivo.gamecube")
                || pkg.equals("com.vivo.gamepad") || pkg.equals("com.vivo.gamespace");
    }

    public static boolean isGameApp(Context c, String pkg) {
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            if (ai.category == ApplicationInfo.CATEGORY_GAME) return true;
            return (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Default selection = every app Android itself marks as a game. */
    public static Set<String> defaultGames(Context c) {
        Set<String> out = new LinkedHashSet<>();
        for (AppEntry e : launchableApps(c)) {
            if (isGameApp(c, e.pkg)) out.add(e.pkg);
        }
        return out;
    }

    public static Set<String> included(Context c) {
        SharedPreferences p = sp(c);
        Set<String> s = null;
        try {
            s = p.getStringSet(KEY_INCLUDED, null);
        } catch (Throwable t) {
            s = null;
        }
        if (s == null) {
            s = defaultGames(c);
            p.edit().putStringSet(KEY_INCLUDED, new HashSet<>(s)).commit();
        }
        Set<String> clean = new HashSet<>();
        for (String pkg : s) {
            if (pkg == null || pkg.contains("#")) continue;   // drops stale clone keys saved earlier
            if (!isExcluded(pkg)) clean.add(pkg);
        }
        if (clean.size() != s.size()) {
            s = clean;
            p.edit().putStringSet(KEY_INCLUDED, new HashSet<>(s)).commit();
        }
        return new HashSet<>(s);
    }

    public static void saveIncluded(Context c, Set<String> s) {
        sp(c).edit().putStringSet(KEY_INCLUDED, new HashSet<>(s)).commit();
    }

    public static void setIncluded(Context c, String pkg, boolean on) {
        Set<String> s = included(c);
        if (on) s.add(pkg);
        else s.remove(pkg);
        saveIncluded(c, s);
    }

    public static boolean isIncluded(Context c, String pkg) {
        return included(c).contains(pkg);
    }
}
