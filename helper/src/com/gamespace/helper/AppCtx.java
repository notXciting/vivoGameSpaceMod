package com.gamespace.helper;

import android.content.Context;

/** Holds the application context so smali hooks that have no Context (e.g. a static switch getter) can reach SharedPreferences. */
public final class AppCtx {
    private static volatile Context app;

    private AppCtx() {
    }

    public static void set(Context c) {
        if (c == null) return;
        try {
            app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        } catch (Throwable t) {
            app = c;
        }
    }

    public static Context get() {
        return app;
    }
}
