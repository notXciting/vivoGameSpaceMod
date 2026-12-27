package com.gamespace.helper;

import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Supplies real-time CPU and GPU load for the Game Space home header ("CPU 12%  GPU 3%").
 *
 * The original code (PhoneStatusPresenter / CpuHelper / QcomGpuStrategy) reads /proc/stat and
 * /sys/class/kgsl/kgsl-3d0/... through vivo's privileged ShellManager service, which a re-signed
 * app cannot use, so the GPU value stays -1 and the header hides the GPU part entirely.
 * This bridge reads the same files directly, falls back to Shizuku when a file is not readable
 * by the app, and overrides the values on every header refresh.
 */
public final class StatusBridge {
    private static final String TAG = "GsStatus";
    private static final long REFRESH_MS = 2000L;
    private static final int SHIZUKU_PERM_CODE = 4243;

    // Files tried for GPU load, in order of usefulness.
    private static final String[] GPU_PATHS = {
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",   // Adreno: "12 %"
            "/sys/class/kgsl/kgsl-3d0/gpubusy",               // Adreno: "<busy> <total>"
            "/sys/kernel/gpu/gpu_busy_percentage",            // MediaTek
            "/sys/kernel/gpu/gpu_utilization",                // MediaTek (some kernels)
            "/sys/class/kgsl/kgsl-3d0/devfreq/gpu/load",      // Adreno devfreq: "<load>@<freq>Hz"
    };

    private static volatile float cpu = -1f;      // 0..1, <0 = unknown
    private static volatile float gpu = -1f;      // 0..1, <0 = unknown
    private static volatile boolean started = false;

    private static long lastIdle = -1L;
    private static long lastTotal = -1L;
    private static long lastGpuLog = 0L;

    private StatusBridge() {
    }

    /** Called from PhoneStatusNewLayout.c(model, animate): overrides cpu/gpu with live values. */
    public static void apply(Object model) {
        if (model == null) return;
        startOnce();
        try {
            float c = cpu;
            float g = gpu;
            if (c < 0f && g < 0f) return;
            Class<?> cls = model.getClass();
            if (c >= 0f) {
                Field fa = cls.getField("a");
                fa.setFloat(model, Math.max(0f, Math.min(1f, c)));
            }
            if (g >= 0f) {
                Field fb = cls.getField("b");
                fb.setFloat(model, Math.max(0f, Math.min(1f, g)));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "apply fail: " + t);
        }
    }

    private static synchronized void startOnce() {
        if (started) return;
        started = true;
        Thread th = new Thread(new Runnable() {
            public void run() {
                for (;;) {
                    try {
                        refresh();
                    } catch (Throwable t) {
                        android.util.Log.w(TAG, "refresh fail: " + t);
                    }
                    try {
                        Thread.sleep(REFRESH_MS);
                    } catch (InterruptedException ie) {
                        return;
                    }
                }
            }
        }, "GsStatus");
        th.setDaemon(true);
        th.start();
    }

    private static void refresh() {
        // ---- CPU: /proc/stat is world readable, no privilege needed.
        String procStat = readDirect("/proc/stat");
        if (procStat == null) {
            String out = shizuku("head -1 /proc/stat");
            if (out != null) procStat = out;
        }
        updateCpu(procStat);

        // ---- GPU: try direct read first; if that produced nothing usable, go through Shizuku.
        boolean ok = updateGpu(collectDirect());
        if (!ok) {
            // One shell command that prints every candidate file separated by markers.
            StringBuilder cmd = new StringBuilder();
            for (int i = 0; i < GPU_PATHS.length; i++) {
                cmd.append("echo @@").append(i).append("@@; cat ").append(GPU_PATHS[i]).append(" 2>/dev/null; ");
            }
            String out = shizuku(cmd.toString());
            if (out != null) {
                String cleaned = cleanMarked(out);
                ok = updateGpu(cleaned);
                if (!ok) logThrottled("gpu still unknown; shizuku output=" + preview(out));
            } else {
                logThrottled("gpu unknown; shizuku unavailable");
            }
        }
    }

    private static String preview(String s) {
        String t = s.replace("\n", "\\n");
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    private static void logThrottled(String msg) {
        long now = System.currentTimeMillis();
        if (now - lastGpuLog < 15000) return;
        lastGpuLog = now;
        android.util.Log.i(TAG, msg);
    }

    /** Joins direct reads of all candidate files with markers, or null when nothing was readable. */
    private static String collectDirect() {
        StringBuilder sb = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < GPU_PATHS.length; i++) {
            String v = readDirect(GPU_PATHS[i]);
            sb.append("@@").append(i).append("@@\n");
            if (v != null) {
                any = true;
                sb.append(v);
            }
        }
        return any ? sb.toString() : null;
    }

    /** Strips the "@@index@@" markers leaving one candidate value per line group. */
    private static String cleanMarked(String s) {
        return s.replaceAll("@@[0-9]+@@", "");
    }

    // ------------------------------------------------------------------ CPU

    private static void updateCpu(String line) {
        if (line == null) return;
        String s = line.trim();
        if (!s.startsWith("cpu ")) {
            int k = s.indexOf("cpu ");
            if (k < 0) return;
            s = s.substring(k).trim();
        }
        String[] p = s.substring(4).trim().split("\\s+");
        if (p.length < 5) return;
        try {
            long idle = Long.parseLong(p[3]);
            long total = 0;
            int n = Math.min(7, p.length);
            for (int i = 0; i < n; i++) total += Long.parseLong(p[i]);
            if (lastTotal >= 0 && total > lastTotal && idle >= lastIdle) {
                long dt = total - lastTotal;
                long di = idle - lastIdle;
                if (dt > 0) {
                    float v = 1f - ((float) di / (float) dt);
                    if (v < 0f) v = 0f;
                    if (v > 1f) v = 1f;
                    cpu = v;
                }
            }
            lastIdle = idle;
            lastTotal = total;
        } catch (Throwable t) {
            // ignore bad line
        }
    }

    // ------------------------------------------------------------------ GPU

    /**
     * Parses "raw" (concatenated contents of GPU_PATHS, markers already removed) and sets {@link #gpu}.
     * Returns true when a 0..1 load was obtained. Handles:
     *   "12 %"                 -> 0.12
     *   "<busy> <total>"       -> busy / total   (only when total > 0)
     *   "<load>@<freq>Hz"      -> load / 100 or a fraction
     *   "12"                   -> 0.12  (only when it is the first non-empty line)
     */
    private static boolean updateGpu(String raw) {
        if (raw == null) return false;
        String[] lines = raw.split("\n");
        // 1) percentage form
        for (String l : lines) {
            String t = l.trim();
            if (!t.contains("%")) continue;
            String num = t.replace("%", "").trim();
            try {
                float v = Float.parseFloat(num) / 100f;
                if (v >= 0f && v <= 1f) {
                    gpu = v;
                    return true;
                }
            } catch (Throwable th) {
            }
        }
        // 2) busy/total pair
        for (String l : lines) {
            String t = l.trim();
            if (t.isEmpty() || t.contains("%")) continue;
            String[] p = t.split("\\s+");
            if (p.length == 2) {
                try {
                    long busy = Long.parseLong(p[0]);
                    long total = Long.parseLong(p[1]);
                    if (total > 0) {
                        float v = (float) busy / (float) total;
                        if (v >= 0f && v <= 1f) {
                            gpu = v;
                            return true;
                        }
                    } else if (busy == 0) {
                        // idle GPU: busy 0 / total 0 -> 0%
                        gpu = 0f;
                        return true;
                    }
                } catch (Throwable th) {
                }
            }
        }
        // 3) devfreq load form: "<load>@<freq>Hz"
        for (String l : lines) {
            String t = l.trim();
            int at = t.indexOf('@');
            if (at > 0) {
                try {
                    float f = Float.parseFloat(t.substring(0, at).trim());
                    float v = f > 1f ? f / 100f : f;
                    if (v >= 0f && v <= 1f) {
                        gpu = v;
                        return true;
                    }
                } catch (Throwable th) {
                }
            }
        }
        // 4) plain number (0..100)
        for (String l : lines) {
            String t = l.trim();
            if (t.isEmpty() || t.contains("%")) continue;
            try {
                float f = Float.parseFloat(t);
                if (f >= 0f && f <= 100f) {
                    gpu = f / 100f;
                    return true;
                }
            } catch (Throwable th) {
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ IO

    private static String readDirect(String path) {
        try {
            File f = new File(path);
            if (!f.exists() || !f.canRead()) return null;
            BufferedReader br = new BufferedReader(new FileReader(f));
            try {
                StringBuilder sb = new StringBuilder();
                String line;
                int n = 0;
                while ((line = br.readLine()) != null && n < 4) {
                    sb.append(line).append('\n');
                    n++;
                }
                return sb.length() == 0 ? null : sb.toString();
            } finally {
                try {
                    br.close();
                } catch (Throwable t) {
                }
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean shizukuReady() {
        try {
            if (!rikka.shizuku.Shizuku.pingBinder()) return false;
            int g = rikka.shizuku.Shizuku.checkSelfPermission();
            if (g != PackageManager.PERMISSION_GRANTED) {
                try {
                    rikka.shizuku.Shizuku.requestPermission(SHIZUKU_PERM_CODE);
                } catch (Throwable t) {
                }
                return false;
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Runs one shell command through Shizuku; returns stdout, or null. */
    private static String shizuku(String cmd) {
        if (!shizukuReady()) return null;
        try {
            Method m = rikka.shizuku.Shizuku.class.getDeclaredMethod("newProcess",
                    String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            StringBuilder sb = new StringBuilder();
            BufferedReader r = new BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            p.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            android.util.Log.w(TAG, "shizuku exec fail: " + t);
            return null;
        }
    }
}
