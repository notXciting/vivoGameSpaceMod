package com.gamespace.helper;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Adds a "Manage apps" button to the Game Space library screens (Game library tab and the
 * app-folder screen). Uses ActivityLifecycleCallbacks so no smali method has to be added to the
 * (method-id-limited) original dex files.
 */
public final class UiHook {
    private static final String TAG_TAG = "gs_manage_apps_injected";
    private static boolean installed = false;

    private UiHook() {
    }

    public static synchronized void install(Context ctx) {
        AppCtx.set(ctx);
        if (installed) return;
        installed = true;
        try {
            final Context app = ctx.getApplicationContext();
            if (!(app instanceof Application)) return;
            ((Application) app).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                public void onActivityCreated(Activity a, Bundle b) {
                }

                public void onActivityStarted(Activity a) {
                }

                public void onActivityResumed(Activity a) {
                    try {
                        TwoThumbBridge.onResume();
                    } catch (Throwable t) {
                    }
                    // The "Manage apps" button is no longer injected on the library screens: Game Space
                    // already offers Settings -> Apps in Game Space -> Manage, which is the only entry point.
                }

                public void onActivityPaused(Activity a) {
                }

                public void onActivityStopped(Activity a) {
                }

                public void onActivitySaveInstanceState(Activity a, Bundle b) {
                }

                public void onActivityDestroyed(Activity a) {
                }
            });
            android.util.Log.i("GsUiHook", "activity hook installed");
        } catch (Throwable t) {
            android.util.Log.e("GsUiHook", "install fail", t);
        }
    }

    private static void inject(final Activity a) {
        View content = a.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) return;
        ViewGroup root = (ViewGroup) content;
        if (root.findViewWithTag(TAG_TAG) != null) return;
        float d = a.getResources().getDisplayMetrics().density;
        TextView tv = new TextView(a);
        tv.setTag(TAG_TAG);
        tv.setText("Manage apps");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding((int) (16 * d), 0, (int) (16 * d), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(18 * d);
        bg.setColor(Color.parseColor("#FF5A2A"));
        tv.setBackground(bg);
        tv.setElevation(4 * d);
        tv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    Intent i = new Intent(a, ManageAppsActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(i);
                } catch (Throwable t) {
                    android.util.Log.e("GsUiHook", "open manage fail", t);
                }
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, (int) (36 * d));
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.topMargin = (int) (12 * d);
        lp.rightMargin = (int) (16 * d);
        root.addView(tv, lp);
    }
}
