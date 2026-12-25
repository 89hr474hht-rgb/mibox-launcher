package com.gathin.tvhome.mibox;

import android.app.ActivityManager;
import android.content.Context;
import android.net.TrafficStats;
import android.os.Debug;
import android.os.Environment;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Locale;

/**
 * The live figures of the monitor page, read once a second and only while that page is open: what Android lets any app
 * see. The processor's load comes from the time each core has spent asleep, as Android 8 and later hide the usual
 * file; what cannot be read is NaN, and shown as such. Off the main thread.
 */
final class Vitals {
    /** Seconds kept, for the curves. */
    static final int SPAN = 60;
    private static final String CPU = "/sys/devices/system/cpu/cpu";

    /** One figure's last minute, oldest first; NaN before it was read. */
    static final class Track {
        final float[] v = new float[SPAN];

        Track() {
            java.util.Arrays.fill(v, Float.NaN);
        }

        void add(float x) {
            System.arraycopy(v, 1, v, 0, SPAN - 1);
            v[SPAN - 1] = x;
        }

        float last() {
            return v[SPAN - 1];
        }

        float max() {
            float m = 0;
            for (float x : v) if (x > m) m = x;
            return m;
        }
    }

    final Track cpu = new Track(), memory = new Track(), down = new Track(), up = new Track(), frames = new Track();
    final int cores = Runtime.getRuntime().availableProcessors();
    final float[] core = new float[cores];
    private final long[] asleep = new long[cores];
    float gigahertz = Float.NaN, own = Float.NaN;
    long memoryUsed, memoryTotal, storageUsed, storageTotal, ownMemory;
    private long at, rx, tx, ownTime;
    private int reads;

    void read(Context c) {
        long now = SystemClock.elapsedRealtimeNanos() / 1000, span = now - at;
        boolean first = at == 0;
        at = now;
        float sum = 0;
        for (int i = 0; i < cores; i++) {
            long s = asleep(i);
            core[i] = first || s < 0 ? Float.NaN : busy(s - asleep[i], span);
            asleep[i] = s;
            sum += core[i];
        }
        cpu.add(sum / cores);
        long khz = 0;
        for (int i = 0; i < cores; i++) khz = Math.max(khz, number(CPU + i + "/cpufreq/scaling_cur_freq"));
        gigahertz = khz <= 0 ? Float.NaN : khz / 1_000_000f;

        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ActivityManager am = c.getSystemService(ActivityManager.class);
        if (am != null) am.getMemoryInfo(m);
        memoryTotal = m.totalMem;
        memoryUsed = m.totalMem - m.availMem;
        memory.add(m.totalMem == 0 ? Float.NaN : 100f * memoryUsed / m.totalMem);

        long r = TrafficStats.getTotalRxBytes(), t = TrafficStats.getTotalTxBytes();
        down.add(first || r < 0 ? Float.NaN : Math.max(0, (r - rx) * 1e6f / span));
        up.add(first || t < 0 ? Float.NaN : Math.max(0, (t - tx) * 1e6f / span));
        rx = r;
        tx = t;

        long mine = Process.getElapsedCpuTime() * 1000;
        own = first ? Float.NaN : 100f * (mine - ownTime) / span / cores;
        ownTime = mine;
        // These two hardly move, and cost more to read.
        if (reads++ % 10 == 0) {
            ownMemory = Debug.getPss() * 1024;
            StatFs s = new StatFs(Environment.getDataDirectory().getPath());
            storageTotal = s.getTotalBytes();
            storageUsed = storageTotal - s.getAvailableBytes();
        }
    }

    /** The share of a span, in microseconds, that a core did not spend asleep, from 0 to 100. */
    static float busy(long asleep, long span) {
        return span <= 0 ? Float.NaN : Math.max(0, Math.min(100, 100f * (span - asleep) / span));
    }

    private static long asleep(int core) {
        long sum = -1;
        for (int k = 0; k < 8; k++) {
            long t = number(CPU + core + "/cpuidle/state" + k + "/time");
            if (t < 0) break;
            sum = Math.max(0, sum) + t;
        }
        return sum;
    }

    /** The number a system file holds, -1 when there is none to read. */
    static long number(String file) {
        if (!new File(file).canRead()) return -1;
        try (BufferedReader in = new BufferedReader(new FileReader(file), 64)) {
            return Long.parseLong(in.readLine().trim());
        } catch (IOException | RuntimeException e) {
            return -1;
        }
    }

    /** Bytes a second, as people read them. */
    static String rate(float bytes) {
        if (Float.isNaN(bytes)) return "…";
        return bytes >= 1_000_000 ? String.format(Locale.FRANCE, "%.1f Mo/s", bytes / 1_000_000) : Math.round(bytes / 1000) + " ko/s";
    }

    /** The top of a curve's scale: the next of 1, 2, 5, 10 and so on above the highest point. */
    static float ceiling(float max, float least) {
        float c = least;
        for (int i = 0; c < max; i++) c *= i % 3 == 1 ? 2.5f : 2f;
        return c;
    }
}
