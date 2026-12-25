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
 * coming back to Home). On true black, a point of light opens into a line and the name rises out of it (OpeningView),
 * with the opening's sound
 * when it is on. It takes {@link #MIN_MS}; the screen then fades away while the home screen settles into place. It is
 * its own full-screen window, so the remote's keys do nothing until it is gone, and any key ends it. With Android's
 * animations off, the finished mark and the name are shown for the same time.
 */
final class BootSplash extends Dialog {
    static final long MIN_MS = OpeningView.LENGTH_MS;
    private static final String PREFS = "mibox_splash", KEY_BOOT = "boot";
    /** A first run of this version long after the box started (an update, say) is not a boot. */
    private static final long LATE_START_MS = 10 * 60_000L;
    /** Ease out, the way things come to rest. */
    private static final Interpolator EASE = Motion.ENTER;

    private static boolean shownThisProcess;
    private static BootSplash showing;

    private final Activity home;
    private final boolean still;
    private long start;
    private boolean begun, leaving;
    private OpeningView opening;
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

    static boolean isShowing(Activity home) {
        BootSplash s = showing;
        return s != null && s.home == home && s.isShowing();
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
        opening = new OpeningView(c);
        root.addView(opening, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0xFF000000));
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
        // The timeline starts once the screen is really shown: at boot the home screen can take seconds to draw
        // its first frame, and the start-up screen appears with it.
        home.getWindow().getDecorView().postDelayed(this::begin, 6000);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) begin();
    }

    private void begin() {
        if (begun || leaving || still || !isShowing()) return;
        begun = true;
        start = SystemClock.uptimeMillis();
        if (Vision.on(home, Vision.START_SOUND)) sound = sound(home);
        clock = ValueAnimator.ofFloat(0f, 1f);
        clock.setDuration(MIN_MS);
        clock.setInterpolator(null);
        clock.addUpdateListener(a -> tick(SystemClock.uptimeMillis() - start));
        clock.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!leaving) leave();
            }
        });
        clock.start();
    }

    /** One frame of the timeline, t ms after the start. */
    private void tick(long t) {
        opening.at(Math.min(1f, (float) t / MIN_MS));
    }

    /** Fades out while the home screen behind settles into place. */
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
        // The black goes with the name, and the home comes up through it to its place.
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        if (content != null) {
            content.setScaleX(1.05f);
            content.setScaleY(1.05f);
            content.animate().scaleX(1f).scaleY(1f).setDuration(900).setInterpolator(EASE).start();
        }
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(560);
        a.setInterpolator(null);
        a.addUpdateListener(x -> opening.leave((float) x.getAnimatedValue()));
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
            m.setOnPreparedListener(android.media.MediaPlayer::start);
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
            if (!m.isPlaying()) return;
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
