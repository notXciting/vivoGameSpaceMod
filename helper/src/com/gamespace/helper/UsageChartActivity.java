package com.gamespace.helper;

import android.app.Activity;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * "Career" replacement: play-time chart per game built ONLY from this phone's usage stats
 * (UsageStatsManager), no vivo account or Game Center server data.
 */
public class UsageChartActivity extends Activity {

    private static final class Row {
        String pkg;
        String label;
        long ms;
        long last;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private boolean hasUsageAccess() {
        try {
            android.app.AppOpsManager ops = (android.app.AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.unsafeCheckOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), getPackageName());
            return mode == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1018);
        root.setPadding(dp(16), dp(10), dp(16), dp(10));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Play time");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button close = new Button(this);
        close.setText("Close");
        close.setAllCaps(false);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        root.addView(header);

        if (!hasUsageAccess()) {
            TextView msg = new TextView(this);
            msg.setText("Usage access is off. Allow it so Game Space can read how long each game was played.");
            msg.setTextColor(0xFF9AA4B2);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            msg.setPadding(0, dp(8), 0, dp(8));
            root.addView(msg);
            Button open = new Button(this);
            open.setText("Open usage access settings");
            open.setAllCaps(false);
            open.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    try {
                        startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    } catch (Throwable t) {
                    }
                }
            });
            root.addView(open, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            setContentView(root);
            return;
        }

        List<Row> rows = loadRows();
        long total = 0;
        for (Row r : rows) total += r.ms;

        TextView sub = new TextView(this);
        sub.setTextColor(0xFF9AA4B2);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        String span = "last " + 7 + " days";
        sub.setText(rows.size() + " apps used, total " + fmt(total) + " (" + span + ")");
        sub.setPadding(0, 0, 0, dp(8));
        root.addView(sub);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        long max = rows.isEmpty() ? 1 : rows.get(0).ms;
        Set<String> games = AppsStore.included(this);

        for (Row r : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, dp(6), 0, dp(6));

            ImageView icon = new ImageView(this);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
            try {
                Drawable d = getPackageManager().getApplicationIcon(r.pkg);
                icon.setImageDrawable(d);
            } catch (Throwable t) {
            }
            line.addView(icon);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(10), 0, 0, 0);

            TextView name = new TextView(this);
            name.setTextColor(Color.WHITE);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            name.setText(r.label + (games.contains(r.pkg) ? "  \u2022 Game Space" : ""));
            col.addView(name);

            // bar
            LinearLayout barBg = new LinearLayout(this);
            barBg.setBackgroundColor(0xFF1C2636);
            LinearLayout.LayoutParams bgLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
            bgLp.topMargin = dp(5);
            LinearLayout barBox = new LinearLayout(this);
            barBox.setOrientation(LinearLayout.HORIZONTAL);
            View fill = new View(this);
            int pct = max <= 0 ? 0 : (int) Math.max(2, Math.round((r.ms * 100.0) / max));
            fill.setBackgroundColor(r.pkg != null && games.contains(r.pkg) ? 0xFFFF5A2A : 0xFF5C6B84);
            LinearLayout.LayoutParams fillLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pct);
            View rest = new View(this);
            LinearLayout.LayoutParams restLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, 100 - pct));
            barBox.addView(fill, fillLp);
            barBox.addView(rest, restLp);
            barBg.addView(barBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            col.addView(barBg, bgLp);

            TextView time = new TextView(this);
            time.setTextColor(0xFF9AA4B2);
            time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            time.setText(fmt(r.ms) + (r.last > 0 ? "   last " + new SimpleDateFormat("MMM d", Locale.US).format(new Date(r.last)) : ""));
            col.addView(time);

            line.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            list.addView(line);
        }
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private String fmt(long ms) {
        long s = ms / 1000L;
        long h = s / 3600;
        long m = (s % 3600) / 60;
        if (h > 0) return h + " h " + m + " min";
        if (m > 0) return m + " min";
        return s + " s";
    }

    private List<Row> loadRows() {
        List<Row> out = new ArrayList<>();
        try {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return out;
            long end = System.currentTimeMillis();
            long start = end - 7L * 24 * 3600 * 1000;
            // use events-based aggregation to get foreground time per package
            android.app.usage.UsageEvents ev = usm.queryEvents(start, end);
            android.app.usage.UsageEvents.Event e = new android.app.usage.UsageEvents.Event();
            java.util.HashMap<String, Long> fg = new java.util.HashMap<>();
            java.util.HashMap<String, Long> startAt = new java.util.HashMap<>();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                String p = e.getPackageName();
                if (p == null) continue;
                if (e.getEventType() == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED) {
                    if (!startAt.containsKey(p)) startAt.put(p, e.getTimeStamp());
                } else if (e.getEventType() == android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED
                        || e.getEventType() == android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED) {
                    Long st = startAt.remove(p);
                    if (st != null) {
                        long d = e.getTimeStamp() - st;
                        if (d > 0) fg.put(p, (fg.containsKey(p) ? fg.get(p) : 0L) + d);
                    }
                }
            }
            for (Map.Entry<String, Long> en : fg.entrySet()) {
                String pkg = en.getKey();
                if (pkg.equals(getPackageName())) continue;
                long ms = en.getValue();
                if (ms < 30000L) continue; // ignore under 30 s
                Row r = new Row();
                r.pkg = pkg;
                r.ms = ms;
                try {
                    ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
                    CharSequence cs = getPackageManager().getApplicationLabel(ai);
                    r.label = cs == null ? pkg : cs.toString();
                } catch (Throwable t) {
                    r.label = pkg;
                }
                out.add(r);
            }
            Collections.sort(out, new Comparator<Row>() {
                public int compare(Row a, Row b) {
                    return b.ms < a.ms ? -1 : (b.ms > a.ms ? 1 : 0);
                }
            });
            if (out.size() > 40) out = new ArrayList<>(out.subList(0, 40));
        } catch (Throwable t) {
            android.util.Log.e("GsUsage", "load fail", t);
        }
        return out;
    }
}
