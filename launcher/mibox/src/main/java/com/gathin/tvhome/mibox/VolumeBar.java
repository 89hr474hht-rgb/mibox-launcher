package com.gathin.tvhome.mibox;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;

/**
 * Shows LaunchOS's volume bar over whatever is on screen when the media volume changes, and says which speaker it is
 * for. It lives in the remote-keys accessibility service, the only kind of window Android lets over every app without
 * another permission; it takes no key and no focus, and goes away with the service in front of the apps that refuse
 * accessibility (A11yPause: SFR TV). It also holds the night cap. Nothing runs while the volume stays put.
 */
final class VolumeBar {
    private static final String VOLUME = "android.media.VOLUME_CHANGED_ACTION", MUTE = "android.media.STREAM_MUTE_CHANGED_ACTION",
            STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE";
    /** The cap gives way after this many presses against it, each within this time of the last. */
    private static final int INSIST = 3;
    private static final long INSIST_MS = 3000;
    /** Android's bar slides away about 3 s after the last press: ours is back at the edge by then, and outlasts it. */
    private static final int COVER_MS = 3700, ANDROID_MS = 2650;
    /** The sleep timer's fade moves the volume itself: no bar, no cap meanwhile. */
    static boolean quiet;

    private final Context c;
    private final AudioManager am;
    private final WindowManager wm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private BarView view;
    private boolean leaving, seen;
    private int lastLevel = -1;
    private boolean lastMute;
    private String lastOut;
    /** When Android last said the volume moved, and on which speaker: the one whose keys the box itself answers. */
    private long heardAt, shownAt;
    private String heardOn = "";
    private int against;
    private long againstAt, freeUntil;
    private SoundPool pool;
    private int tick;

    private final BroadcastReceiver heard = new BroadcastReceiver() {
        @Override
        public void onReceive(Context x, Intent i) {
            if (i.getIntExtra(STREAM, -1) == AudioManager.STREAM_MUSIC) changed();
        }
    };
    private final Runnable hide = this::hide, rest = () -> {
        if (view != null && !seen) view.rest();
    }, edge = () -> {
        if (view != null) view.dockAgain();
    };

    VolumeBar(Context service) {
        c = service;
        am = c.getSystemService(AudioManager.class);
        wm = c.getSystemService(WindowManager.class);
    }

    void start() {
        IntentFilter f = new IntentFilter(VOLUME);
        f.addAction(MUTE);
        c.registerReceiver(heard, f);
        lastLevel = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        lastMute = am.isStreamMute(AudioManager.STREAM_MUSIC);
        lastOut = AudioOut.read(c).name;
        // Made ahead and drawn once out of sight, or Android's bar would be seen for half a second at the first press.
        if (Vision.on(c, Vision.BAR) && Vision.on(c, Vision.BAR_COVER) && window(new BarView.Look(c, Vision.get(c, Vision.BAR_STYLE)), false)) {
            view.level((float) lastLevel / Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), lastMute, "", false, true);
            view.rest();
        }
    }

    /** Android's own bar just came up: with nothing left to turn it says no more than that, and ours goes over it. */
    void androidBar() {
        long at = SystemClock.uptimeMillis();
        main.postDelayed(() -> {
            if (quiet || heardAt >= at - 500 || !Vision.on(c, Vision.BAR) || !Vision.on(c, Vision.BAR_COVER)) return;
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            show((float) am.getStreamVolume(AudioManager.STREAM_MUSIC) / max, am.isStreamMute(AudioManager.STREAM_MUSIC), AudioOut.read(c), false);
        }, 0);
    }

    void stop() {
        try {
            c.unregisterReceiver(heard);
        } catch (IllegalArgumentException ignored) {
            // Never started.
        }
        main.removeCallbacksAndMessages(null);
        remove();
        if (pool != null) pool.release();
        pool = null;
    }

    private void changed() {
        if (quiet) return;
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean mute = am.isStreamMute(AudioManager.STREAM_MUSIC);
        String out = AudioOut.read(c).name;
        // Changing speaker changes the volume too, as each has its own: that is not somebody pressing the key.
        boolean moved = !out.equals(lastOut);
        lastOut = out;
        heardAt = SystemClock.uptimeMillis();
        if (!moved) heardOn = out;
        if (v == lastLevel && mute == lastMute && !moved) return;
        boolean up = v > lastLevel;
        lastLevel = v;
        lastMute = mute;
        boolean capped = false;
        if (up && !moved) {
            int cap = cap(max);
            if (cap >= 0 && v > cap) {
                capped = true;
                lastLevel = cap;
                am.setStreamVolume(AudioManager.STREAM_MUSIC, cap, 0);
                v = cap;
            }
        }
        if (!Vision.on(c, Vision.BAR)) return;
        show((float) v / max, mute, AudioOut.read(c), capped);
        if (capped && view != null) view.nudge(1);
        if (!mute && Vision.on(c, Vision.BAR_TICK)) tick();
    }

    /**
     * The remote's volume key went down. At the end of the scale Android says nothing, as the level stays put: the bar
     * is shown all the same, with a small push. Only for a speaker whose level the box was seen to hold: on the TV's
     * own speakers the key goes to the TV over HDMI, and its level is not known here.
     */
    void pressed(boolean up) {
        long at = SystemClock.uptimeMillis();
        main.postDelayed(() -> {
            if (quiet || heardAt >= at || !Vision.on(c, Vision.BAR) || am.isVolumeFixed()) return;
            AudioOut out = AudioOut.read(c);
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (!out.bluetooth && !out.name.equals(heardOn) || !atEnd(v, max, up)) return;
            show((float) v / max, am.isStreamMute(AudioManager.STREAM_MUSIC), out, false);
            if (view != null) view.nudge(up ? 1 : -1);
        }, 120);
    }

    static boolean atEnd(int v, int max, boolean up) {
        return up ? v >= max : v <= 0;
    }

    /** The highest level allowed now, or -1. */
    private int cap(int max) {
        if (!Vision.on(c, Vision.NIGHT) || !Vision.night(Vision.hour(), Vision.number(c, Vision.NIGHT_FROM), Vision.number(c, Vision.NIGHT_TO))) return -1;
        long now = System.currentTimeMillis();
        if (now < freeUntil) return -1;
        long up = SystemClock.elapsedRealtime();
        against = up - againstAt < INSIST_MS ? against + 1 : 1;
        againstAt = up;
        if (against >= INSIST) {
            java.util.Calendar end = java.util.Calendar.getInstance();
            int to = Vision.number(c, Vision.NIGHT_TO);
            if (end.get(java.util.Calendar.HOUR_OF_DAY) >= to) end.add(java.util.Calendar.DAY_OF_YEAR, 1);
            end.set(java.util.Calendar.HOUR_OF_DAY, to);
            end.set(java.util.Calendar.MINUTE, 0);
            freeUntil = end.getTimeInMillis();
            return -1;
        }
        return Math.max(1, max * Vision.number(c, Vision.NIGHT_LEVEL) / 100);
    }

    private void show(float level, boolean mute, AudioOut out, boolean capped) {
        main.removeCallbacks(hide);
        boolean first = view == null || !seen;
        BarView.Look look = new BarView.Look(c, Vision.get(c, Vision.BAR_STYLE));
        if (first) {
            if (!window(look, true)) return;
            view.animated(Vision.moves(c));
        }
        view.level(level, mute, out.bluetooth ? out.name : "", capped, first);
        if (first || leaving) view.enter();
        long now = SystemClock.uptimeMillis();
        if (look.cover && (first || now - shownAt > ANDROID_MS)) view.dock();
        shownAt = now;
        leaving = false;
        int time = Vision.number(c, Vision.BAR_TIME);
        main.removeCallbacks(edge);
        if (look.cover) main.postDelayed(edge, ANDROID_MS);
        main.postDelayed(hide, look.cover ? COVER_MS : time);
    }

    /**
     * The bar's window, made or moved to where it is set now. Out of sight it is fully transparent, which Android leaves
     * out of the picture altogether, and it draws nothing.
     */
    private boolean window(BarView.Look look, boolean show) {
        try {
            WindowManager.LayoutParams p = place(look);
            p.alpha = show ? 1 : 0;
            if (view == null) {
                BarView v = new BarView(c);
                v.look(look);
                wm.addView(v, p);
                view = v;
            } else {
                if (show) view.look(look);
                wm.updateViewLayout(view, p);
            }
            seen = show;
            return true;
        } catch (RuntimeException e) {
            Logs.failed("VolumeBar.window", e);   // the service is going away: Android's own bar is still there
            view = null;
            return false;
        }
    }

    private WindowManager.LayoutParams place(BarView.Look l) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        p.setTitle("LaunchOS volume");
        p.gravity = gravity(l.place);
        if (l.cover) return p;   // the bar knows its own distance from the edge
        // The bar's own room for its shadow takes it to the safe area's edge.
        p.x = Vision.px(c, (p.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL ? 0 : 32);
        p.y = Vision.px(c, (p.gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.CENTER_VERTICAL ? 0 : 14);
        return p;
    }

    static int gravity(String place) {
        switch (place) {
            case "haut":
                return Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            case "gauche":
                return Gravity.START | Gravity.CENTER_VERTICAL;
            case "hautdroite":
                return Gravity.END | Gravity.TOP;
            case "hautgauche":
                return Gravity.START | Gravity.TOP;
            case "bas":
                return Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            default:
                return Gravity.END | Gravity.CENTER_VERTICAL;
        }
    }

    private void hide() {
        if (view == null || leaving) return;
        leaving = true;
        view.leave(() -> {
            if (!leaving) return;
            if (!Vision.on(c, Vision.BAR_COVER)) remove();
            else if (window(new BarView.Look(c, Vision.get(c, Vision.BAR_STYLE)), false)) main.postDelayed(rest, 300);
            leaving = false;
        });
    }

    private void remove() {
        leaving = seen = false;
        if (view == null) return;
        try {
            wm.removeViewImmediate(view);
        } catch (IllegalArgumentException ignored) {
            // Already gone with the service's window token.
        }
        view = null;
    }

    private void tick() {
        // Android's own "navigation sounds" switch rules this one too.
        if (Settings.System.getInt(c.getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 1) == 0) return;
        if (pool != null) {
            pool.play(tick, 0.5f, 0.5f, 1, 0, 1f);
            return;
        }
        pool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener((s, id, status) -> {
            if (status == 0) s.play(id, 0.5f, 0.5f, 1, 0, 1f);
        });
        tick = pool.load(c, R.raw.vision_tick, 1);
    }
}
