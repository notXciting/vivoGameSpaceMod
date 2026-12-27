package com.gamespace.helper;

import android.content.Context;
import android.content.Intent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Navigation helpers called from patched Game Space smali. */
public final class NavBridge {
    private NavBridge() {
    }

    /** Removes the hardcoded Game Center promo entry (package com.vivo.game) from any rail list. */
    public static List<?> filter(List<?> in) {
        if (in == null) return null;
        try {
            boolean has = false;
            for (Object o : in) {
                if (o != null) {
                    try {
                        Object pk = o.getClass().getMethod("getPackageName").invoke(o);
                        if ("com.vivo.game".equals(pk) || "com.vivo.gamecube".equals(pk)) {
                            has = true;
                            break;
                        }
                    } catch (Throwable t) {
                    }
                }
            }
            if (!has) return in;
            List<Object> out = new ArrayList<>();
            for (Object o : in) {
                Object pk = null;
                try {
                    pk = o.getClass().getMethod("getPackageName").invoke(o);
                } catch (Throwable t) {
                }
                if (!"com.vivo.game".equals(pk) && !"com.vivo.gamecube".equals(pk)) out.add(o);
            }
            return out;
        } catch (Throwable t) {
            return in;
        }
    }

    /** Opens the original Game Space Usage screen (hex chart, 7-day line, per-game bars) built from local usage stats. */
    public static void openUsage(View v) {
        if (v == null) return;
        Context c = v.getContext();
        try {
            Intent i = new Intent();
            i.setClassName(c.getPackageName(), "com.vivo.gamespace.ui.main.usage.page.GSUsageActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            android.util.Log.e("GsNav", "open usage fail", t);
        }
    }

    /** Opens Game Memories (screenshots and recordings) — used by the Highlights tab. */
    public static void openMoments(View v) {
        if (v == null) return;
        Context c = v.getContext();
        try {
            Intent i = new Intent();
            i.setClassName(c.getPackageName(), "com.vivo.gamespace.video.GSMomentActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            android.util.Log.e("GsNav", "open moments fail", t);
        }
    }
}
