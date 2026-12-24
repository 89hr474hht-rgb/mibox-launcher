package com.gathin.launchos.tv;

import android.app.Activity;
import android.view.Display;
import android.view.WindowManager;

/**
 * Experimental (Réglages › Lecture, off by default): asks the television for a refresh rate that is a multiple of the
 * film's, so 24 images per second do not judder on a 60 Hz screen. Only between modes of the same size, and only when
 * the box offers one; the screen goes black for a moment while it changes. The choice is pure, tested on the JVM.
 */
final class FrameRate {
    /** How far from a multiple a rate may be, per image: 23.976 on 24 Hz is fine, 25 on 24 Hz is not. */
    private static final float CLOSE = 0.0015f;

    private FrameRate() {
    }

    /**
     * The index of the mode to switch to, or -1 to stay. Each mode is {width, height, Hz}. A mode that already fits is
     * kept; among several, the closest to the exact multiple, then the slowest.
     */
    static int pick(float fps, float[][] modes, int current) {
        if (!(fps >= 10 && fps <= 120) || current < 0 || current >= modes.length || off(fps, modes[current][2]) <= CLOSE) {
            return -1;
        }
        int best = -1;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i][0] != modes[current][0] || modes[i][1] != modes[current][1]) continue;
            float d = off(fps, modes[i][2]);
            if (d > CLOSE) continue;
            if (best < 0 || d < off(fps, modes[best][2]) - 1e-4f
                    || (Math.abs(d - off(fps, modes[best][2])) <= 1e-4f && modes[i][2] < modes[best][2])) best = i;
        }
        return best;
    }

    /** How far hz is from the nearest multiple of fps, relative to it; 1 when it is slower than fps. */
    private static float off(float fps, float hz) {
        int times = Math.round(hz / fps);
        return times < 1 ? 1 : Math.abs(hz - times * fps) / hz;
    }

    /** Applies it to the screen; fps 0 or less gives the box its own rate back. */
    static void apply(Activity a, float fps) {
        WindowManager.LayoutParams lp = a.getWindow().getAttributes();
        int wanted = 0;
        if (fps > 0 && Options.matchFrameRate(a)) {
            Display display = a.getWindowManager().getDefaultDisplay();
            Display.Mode[] modes = display.getSupportedModes();
            float[][] m = new float[modes.length][];
            int current = -1;
            for (int i = 0; i < modes.length; i++) {
                m[i] = new float[]{modes[i].getPhysicalWidth(), modes[i].getPhysicalHeight(), modes[i].getRefreshRate()};
                if (modes[i].getModeId() == display.getMode().getModeId()) current = i;
            }
            int at = pick(fps, m, current);
            // Already on a fitting mode: it is kept by asking for it, or by leaving everything as it is.
            wanted = at >= 0 ? modes[at].getModeId() : lp.preferredDisplayModeId;
        }
        if (lp.preferredDisplayModeId == wanted) return;
        lp.preferredDisplayModeId = wanted;
        a.getWindow().setAttributes(lp);
    }
}
