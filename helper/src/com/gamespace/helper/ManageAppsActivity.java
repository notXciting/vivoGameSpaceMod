package com.gamespace.helper;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * "Apps in Game Space": styled with Game Space's own resources (gs_manage_apps layouts, SwitchButton,
 * gradient buttons). Lets the user add or remove any installed app from the Game Space list.
 */
public class ManageAppsActivity extends Activity {
    private final List<AppsStore.AppEntry> all = new ArrayList<>();
    private final List<AppsStore.AppEntry> shown = new ArrayList<>();
    private Set<String> included = new HashSet<>();
    private BaseAdapter adapter;
    private TextView countView;
    private TextView chipGames, chipAll, chipClear, saveBtn, usageBtn;
    private EditText search;

    private int id(String name) {
        return getResources().getIdentifier(name, "id", getPackageName());
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        goFullscreen();
        included = AppsStore.included(this);
        all.addAll(AppsStore.launchableApps(this));
        shown.addAll(all);

        int layoutId = getResources().getIdentifier("gs_manage_apps", "layout", getPackageName());
        if (layoutId > 0) {
            try {
                setContentView(layoutId);
                applyInsets();
                bindGameSpaceUi();
                HideAppBridge.promptPermissionIfNeeded();
                return;
            } catch (Throwable t) {
                android.util.Log.e("GsManage", "gs layout inflate fail", t);
            }
        }
        buildFallbackUi();
    }

    /** Hides the status bar and lets the window draw into the cutout like the other Game Space screens. */
    private void goFullscreen() {
        try {
            getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                getWindow().setAttributes(lp);
            }
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.layoutInDisplayCutoutMode =
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                getWindow().setAttributes(lp);
            }
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
                android.view.WindowInsetsController c = getWindow().getInsetsController();
                if (c != null) {
                    c.hide(android.view.WindowInsets.Type.statusBars() | android.view.WindowInsets.Type.navigationBars());
                    c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            } else {
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
            }
        } catch (Throwable t) {
            android.util.Log.w("GsManage", "fullscreen fail", t);
        }
    }

    /** Full-screen behaviour matching the other Game Space screens: no extra window padding is
     *  added, so the layout uses its own 26dp side margins and the background fills the whole
     *  display, extending right up to (and under) the camera cutout. */
    private void applyInsets() {
        final View root = findViewById(android.R.id.content);
        if (root == null) return;
        root.setPadding(0, 0, 0, 0);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                v.setPadding(0, 0, 0, 0);
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    // ------------------------------------------------------------------ Game Space styled UI

    private void bindGameSpaceUi() {
        View back = findViewById(id("gs_ma_back"));
        if (back != null) back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        countView = (TextView) findViewById(id("gs_ma_count"));
        chipGames = (TextView) findViewById(id("gs_ma_chip_games"));
        chipAll = (TextView) findViewById(id("gs_ma_chip_all"));
        chipClear = (TextView) findViewById(id("gs_ma_chip_clear"));
        saveBtn = (TextView) findViewById(id("gs_ma_save"));
        usageBtn = (TextView) findViewById(id("gs_ma_usage"));
        search = (EditText) findViewById(id("gs_ma_search"));
        ListView list = (ListView) findViewById(id("gs_ma_list"));

        if (chipGames != null) chipGames.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                included = AppsStore.defaultGames(ManageAppsActivity.this);
                AppsStore.saveIncluded(ManageAppsActivity.this, included);
                adapter.notifyDataSetChanged();
                updateSummary();
            }
        });
        if (chipAll != null) chipAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                included = new HashSet<>();
                for (AppsStore.AppEntry e : all) included.add(e.pkg);
                AppsStore.saveIncluded(ManageAppsActivity.this, included);
                adapter.notifyDataSetChanged();
                updateSummary();
            }
        });
        if (chipClear != null) chipClear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                included = new HashSet<>();
                AppsStore.saveIncluded(ManageAppsActivity.this, included);
                adapter.notifyDataSetChanged();
                updateSummary();
            }
        });
        if (saveBtn != null) saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveAndRestart();
            }
        });
        if (usageBtn != null) usageBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Throwable t) {
                    Toast.makeText(ManageAppsActivity.this, "Open Settings > Special permissions > Usage access and allow Game Space", Toast.LENGTH_LONG).show();
                }
            }
        });
        if (search != null) {
            search.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filter(s == null ? "" : s.toString());
                }

                public void afterTextChanged(Editable s) {
                }
            });
        }
        int rowId = getResources().getIdentifier("gs_manage_apps_row", "layout", getPackageName());
        adapter = new AppAdapter(rowId);
        if (list != null) {
            list.setAdapter(adapter);
            try {
                list.setDivider(new android.graphics.drawable.ColorDrawable(0x00000000));
            } catch (Throwable t) {
            }
            list.setDividerHeight(dp(8));
        }
        updateSummary();
    }

    private void filter(String q) {
        shown.clear();
        String query = q.trim().toLowerCase();
        for (AppsStore.AppEntry e : all) {
            if (query.length() == 0 || e.label.toLowerCase().contains(query) || e.pkg.toLowerCase().contains(query)) {
                shown.add(e);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void updateSummary() {
        if (countView != null) {
            countView.setText(included.size() + " of " + all.size() + " apps");
        }
    }

    /** Saves the selection, resets the Game Space list state and relaunches Game Space so it re-reads the list. */
    private void saveAndRestart() {
        AppsStore.saveIncluded(this, included);
        try {
            Class<?> cls = Class.forName("com.vivo.gamespace.ui.main.biz.GSLocalGame");
            cls.getMethod("h").invoke(null);
        } catch (Throwable t) {
            android.util.Log.e("GsManage", "list reset fail", t);
        }
        boolean started = false;
        try {
            Intent i = new Intent();
            i.setComponent(new ComponentName(getPackageName(), "com.vivo.gamespace.ui.splash.GameSpaceSplashActivity"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            started = true;
        } catch (Throwable t) {
            android.util.Log.e("GsManage", "relaunch fail", t);
        }
        Toast.makeText(this, started ? "Saved. Restarting Game Space..." : "Saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    private static void setSwitchFlag(View sw, boolean on) {
        try {
            sw.getClass().getMethod("setFlag", boolean.class).invoke(sw, on);
        } catch (Throwable t) {
            // fallback: leave as is
        }
    }

    private final class AppAdapter extends BaseAdapter {
        private final int rowLayout;

        AppAdapter(int rowLayout) {
            this.rowLayout = rowLayout;
        }

        public int getCount() {
            return shown.size();
        }

        public Object getItem(int position) {
            return shown.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        public View getView(int position, View convertView, ViewGroup parent) {
            final ManageAppsActivity self = ManageAppsActivity.this;
            final AppsStore.AppEntry e = shown.get(position);
            LinearLayout row;
            if (convertView instanceof LinearLayout) {
                row = (LinearLayout) convertView;
            } else {
                row = (LinearLayout) LayoutInflater.from(self).inflate(rowLayout, parent, false);
            }
            ImageView icon = (ImageView) row.findViewById(id("gs_ma_icon"));
            TextView name = (TextView) row.findViewById(id("gs_ma_name"));
            TextView pkg = (TextView) row.findViewById(id("gs_ma_pkg"));
            final View sw = row.findViewById(id("gs_ma_switch"));
            if (icon != null) {
                try {
                    Drawable d = self.getPackageManager().getApplicationIcon(e.pkg);
                    icon.setImageDrawable(d);
                } catch (Throwable t) {
                    icon.setImageDrawable(null);
                }
            }
            if (name != null) name.setText(e.label);
            if (pkg != null) pkg.setText(e.pkg);
            final boolean on = included.contains(e.pkg);
            if (sw != null) {
                setSwitchFlag(sw, on);
                sw.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        toggle(e);
                    }
                });
            }
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    toggle(e);
                }
            });
            return row;
        }
    }

    private void toggle(AppsStore.AppEntry e) {
        if (included.contains(e.pkg)) included.remove(e.pkg);
        else included.add(e.pkg);
        AppsStore.saveIncluded(this, included);
        adapter.notifyDataSetChanged();
        updateSummary();
    }

    // ------------------------------------------------------------------ fallback (old) UI

    private void buildFallbackUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1018);
        int pad = dp(16);
        root.setPadding(pad, dp(8), pad, dp(8));

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Manage apps");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        headerRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(headerRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final android.widget.Button save = new android.widget.Button(this);
        save.setText("Save & restart");
        save.setAllCaps(false);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveAndRestart();
            }
        });
        root.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        ListView list = new ListView(this);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        final BaseAdapter simple = new BaseAdapter() {
            public int getCount() {
                return shown.size();
            }

            public Object getItem(int position) {
                return shown.get(position);
            }

            public long getItemId(int position) {
                return position;
            }

            public View getView(int position, View convertView, ViewGroup parent) {
                final ManageAppsActivity self = ManageAppsActivity.this;
                final AppsStore.AppEntry e = shown.get(position);
                LinearLayout row = new LinearLayout(self);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(6), dp(10), dp(6), dp(10));
                TextView tv = new TextView(self);
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tv.setText(e.label);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                android.widget.CheckBox cb = new android.widget.CheckBox(self);
                cb.setChecked(included.contains(e.pkg));
                cb.setClickable(false);
                row.addView(cb);
                row.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        toggle(e);
                    }
                });
                return row;
            }
        };
        adapter = simple;
        list.setAdapter(simple);
    }
}
