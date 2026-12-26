package com.gathin.tvhome.mibox;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;

import com.gathin.launchos.design.Motion;

/**
 * LaunchOS's start-up screen: once per boot, the first time the home screen comes up after the box starts (never when
 * coming back to Home). On true black, seven strings of light open on the name (OpeningView), with
 * the opening's sound when it is on. The home screen gets ready behind the black first and then keeps still, so the
 * opening has the box to itself for {@link #MIN_MS}; the black then fades onto the wallpaper, and once this window is
 * gone the home's parts arrive: never two screens drawn at a time, the box being at its busiest. It is
 * its own full-screen window, so the remote's keys do nothing until it is gone, and any key ends it. With Android's
 * animations off, the finished mark and the name are shown for the same time.
 */
final class BootSplash extends Dialog {
    static final long MIN_MS = Math.round(OpeningView.LENGTH_MS * (1 - OpeningView.FROM));
    private static final String PREFS = "mibox_splash", KEY_BOOT = "boot";
    /** A first run of this version long after the box started (an update, say) is not a boot. */
    private static final long LATE_START_MS = 10 * 60_000L;
    /** The name goes, then the black; the home's parts start to come right after (VisionHome.enter). */
    static final long LEAVE_MS = 640;
    /** How long the opening waits, on black, for the home screen to have its apps and pictures. */
    private static final long HOME_MS = 1500;
    /** Ease out, the way things come to rest. */
    private static final Interpolator EASE = Motion.ENTER;

    private static boolean shownThisProcess;
    private static BootSplash showing;

    private final Activity home;
    private final boolean still;
    private boolean begun, leaving, homeReady, focused, soundReady;
    private final long asked = SystemClock.uptimeMillis();
    private OpeningView opening;
    private final ColorDrawable black = new ColorDrawable(0xFF000000);
    private android.media.MediaPlayer sound;
    private ValueAnimator clock;
    private Runnable onGone;

    private BootSplash(Activity home) {
        super(home, android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.home = home;
        still = !Motion.on();
    }

    /** True for the first home screen of this boot; remembers the boot, so it is true once. */
    static boolean firstHomeOfBoot(Context context) {
        if (shownThisProcess) return false;
        int boot = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean known = p.contains(KEY_BOOT);
        int seen = p.getInt(KEY_BOOT, Integer.MIN_VALUE);
        if (boot != -1 && boot == seen) return false;
        p.edit().putInt(KEY_BOOT, boot).apply();
        long up = SystemClock.elapsedRealtime();
        if (boot == -1 || !known) return up < LATE_START_MS;   // no boot counter, or first run of this version
        return true;
    }

    /** Shows the start-up screen over the home screen; then runs onGone once it has faded out. */
    static void show(Activity home, Runnable onGone) {
        shownThisProcess = true;
        BootSplash s = new BootSplash(home);
        s.onGone = onGone;
        showing = s;
        s.show();
    }

    /** Again, full screen, for whoever asks from the settings. */
    static void replay(Activity from) {
        show(from, null);
        homeReady(from);
    }

    static boolean isShowing(Activity home) {
        BootSplash s = showing;
        return s != null && s.home == home && s.isShowing();
    }

    /** From the opening's first picture to its last: whatever the home behind has to change waits. */
    static boolean playing(Activity home) {
        BootSplash s = showing;
        return s != null && s.home == home && s.begun && s.isShowing();
    }

    /** The home screen behind has what it shows and has nothing left to do: the opening can play. */
    static void homeReady(Activity home) {
        BootSplash s = showing;
        if (s == null || s.home != home || s.homeReady) return;
        s.homeReady = true;
        if (s.focused) s.begin();
    }

    /** The home screen is going away: close the start-up screen with it, at once. */
    static void dismissFor(Activity home) {
        BootSplash s = showing;
        if (s == null || s.home != home) return;
        s.onGone = null;
        if (s.clock != null) s.clock.cancel();
        if (s.isShowing()) {
            try {
                s.dismiss();
            } catch (IllegalArgumentException ignored) {
                // The window was already gone with its activity.
            }
        }
        showing = null;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Context c = getContext();

        FrameLayout root = new FrameLayout(c);
        root.setBackground(black);
        opening = new OpeningView(c, true);
        root.addView(opening, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        Window w = getWindow();
        if (w != null) {
            // See-through from the start, the black being drawn inside: changing it at the end would make Android
            // build the window's surface again in the middle of the fade.
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setFormat(android.graphics.PixelFormat.TRANSLUCENT);
            w.setWindowAnimations(0);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        setCancelable(false);

        if (still) {
            if (Vision.on(home, Vision.START_SOUND)) sound = sound(home);
            opening.at(1);
            home.getWindow().getDecorView().postDelayed(this::leave, MIN_MS);
            return;
        }
        // Loaded now, started with the first picture.
        if (Vision.on(home, Vision.START_SOUND)) {
            sound = sound(home, m -> {
                soundReady = true;
                if (begun) m.start();
            });
        }
        // The timeline starts once the screen is really shown: at boot the home screen can take seconds to draw
        // its first frame, and the start-up screen appears with it.
        home.getWindow().getDecorView().postDelayed(this::begin, 6000);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || focused) return;
        focused = true;
        if (homeReady) begin();
        else home.getWindow().getDecorView().postDelayed(this::begin, HOME_MS);
    }

    private void begin() {
        if (begun || leaving || still || !isShowing()) return;
        begun = true;
        count();
        if (sound != null && soundReady) sound.start();
        clock = ValueAnimator.ofFloat(OpeningView.FROM, 1f);
        clock.setDuration(MIN_MS);
        clock.setInterpolator(null);
        clock.addUpdateListener(a -> opening.at((float) a.getAnimatedValue()));
        clock.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!leaving) leave();
            }
        });
        clock.start();
    }

    /**
     * Counts the pictures really shown, from the opening's first to the home in its place, and writes one line to the log:
     * the box is at its busiest here, and only the box can say how smooth it was.
     */
    private void count() {
        long shown = SystemClock.uptimeMillis();
        android.view.Choreographer ch = android.view.Choreographer.getInstance();
        StringBuilder late = new StringBuilder();
        ch.postFrameCallback(new android.view.Choreographer.FrameCallback() {
            private long first, last;
            private int n;

            @Override
            public void doFrame(long now) {
                if (first == 0) first = now;
                else if (now - last > 40_000_000L) late.append(' ').append((last - first) / 1_000_000).append('+').append((now - last) / 1_000_000);
                last = now;
                n++;
                if (now - first < (MIN_MS + 2200) * 1_000_000L) ch.postFrameCallback(this);
                else Logs.measure("opening: waited " + (shown - asked) + " ms, home ready " + homeReady + ", " + n + " pictures in "
                        + (now - first) / 1_000_000 + " ms, late:" + late);
            }
        });
    }

    /** Fades out while the home screen's parts arrive. */
    private void leave() {
        if (leaving) return;
        leaving = true;
        if (clock != null) clock.cancel();
        View content = home.findViewById(android.R.id.content);
        View root = getWindow() != null ? getWindow().getDecorView() : null;
        if (still || root == null) {
            dismiss();
            return;
        }
        // The black goes with the name, and the home comes up through it: Vision's part by part, the classic one whole.
        if (!MiboxInit.enter(home) && content != null) {
            content.setScaleX(1.05f);
            content.setScaleY(1.05f);
            content.animate().scaleX(1f).scaleY(1f).setDuration(900).setInterpolator(EASE).start();
        }
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(LEAVE_MS);
        a.setInterpolator(null);
        a.addUpdateListener(x -> {
            float share = (float) x.getAnimatedValue();
            black.setAlpha(OpeningView.black(share));
            opening.leave(share);
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                dismiss();
            }
        });
        a.start();
    }

    @Override
    public void dismiss() {
        soften(sound);
        sound = null;
        super.dismiss();
        if (showing == this) showing = null;
        MiboxInit.enter(home);   // nothing to do when it already came in
        Runnable r = onGone;
        onGone = null;
        if (r != null) r.run();
    }

    /** Any key ends it: the remote never stays dead behind it. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // Keys do nothing else while it shows; any key lets the home screen through at once.
        if (event.getAction() == KeyEvent.ACTION_UP) leave();
        return true;
    }

    // ---- the opening's sound ----

    /** Plays the opening's sound at the chosen level; null at night, or when Android will not. */
    static android.media.MediaPlayer sound(Context c) {
        return sound(c, android.media.MediaPlayer::start);
    }

    private static android.media.MediaPlayer sound(Context c, android.media.MediaPlayer.OnPreparedListener ready) {
        if (Vision.night(Vision.hour(), 22, 7)) return null;
        try {
            android.media.MediaPlayer m = new android.media.MediaPlayer();
            m.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            try (android.content.res.AssetFileDescriptor f = c.getResources().openRawResourceFd(R.raw.vision_opening)) {
                m.setDataSource(f);
            }
            float v = Vision.number(c, Vision.START_VOLUME) / 100f;
            m.setVolume(v, v);
            m.setOnPreparedListener(ready);
            m.setOnCompletionListener(android.media.MediaPlayer::release);
            m.prepareAsync();
            return m;
        } catch (java.io.IOException | RuntimeException e) {
            Logs.failed("BootSplash.sound", e);
            return null;
        }
    }

    /** The opening without its picture: only the sound, for whoever turned the animation off. */
    static void soundOnly(Activity home) {
        shownThisProcess = true;
        if (Vision.on(home, Vision.START_SOUND)) sound(home);
    }

    /** Skipped before its end, the sound leaves in a third of a second rather than being cut. */
    private static void soften(android.media.MediaPlayer m) {
        if (m == null) return;
        try {
            if (!m.isPlaying()) {
                m.release();
                return;
            }
        } catch (IllegalStateException e) {
            return;   // finished and released
        }
        if (m.getCurrentPosition() > MIN_MS - 200) return;   // played to its end: the tail rings on over the home
        ValueAnimator a = ValueAnimator.ofFloat(1f, 0f).setDuration(320);
        a.addUpdateListener(x -> {
            float v = (float) x.getAnimatedValue();
            try {
                m.setVolume(v * 0.5f, v * 0.5f);
                if (v == 0f) m.release();
            } catch (IllegalStateException ignored) {
                a.cancel();   // it ended on its own meanwhile
            }
        });
        a.start();
    }

}
