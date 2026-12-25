package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * The start-up screen, shown over the activity's window when the app is opened from the launcher (not when coming
 * back to it). It is LaunchOS's own opening, shorter and without a sound: a point of light opens into a line,
 * "LaunchOS TV" rises out of it, and the line closes. {@link #LENGTH_MS} in all, one animator; MainActivity calls
 * {@link #leave} on any key and lets the key through. With Android's animations off it is shown still, briefly.
 * Main thread only.
 *
 * <p>While it covers the window, the app behind it is made fully transparent: the renderer then skips it, so each
 * frame of the animation draws only the name instead of the whole page under it, and the box's GPU and CPU are
 * left to the first load. {@link #leave} gives the page back before the fade.
 */
final class StartScreen {
    private static final long LENGTH_MS = 1500;
    private static final PathInterpolator EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);
    private static final PathInterpolator BOTH = new PathInterpolator(0.65f, 0f, 0.35f, 1f);

    private final Activity activity;
    private final FrameLayout screen;
    private final NameView name;
    private final boolean still;
    private ValueAnimator clock;
    private boolean leaving;

    private StartScreen(Activity a) {
        activity = a;
        still = Settings.Global.getFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        screen = new FrameLayout(a);
        screen.setBackgroundColor(a.getColor(R.color.page));
        screen.setClickable(true);
        name = new NameView(a);
        screen.addView(name, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Covers the activity's window with the start-up screen and plays it; returns it so keys can end it. */
    static StartScreen show(Activity a) {
        StartScreen s = new StartScreen(a);
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        decor.addView(s.screen, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        s.start();
        return s;
    }

    boolean showing() {
        return screen.getParent() != null && !leaving;
    }

    private void start() {
        View content = activity.findViewById(android.R.id.content);
        if (content != null) content.setAlpha(0f);
        // Whatever happens to the animator (the app left before its first frame), the page comes back.
        screen.postDelayed(this::leave, LENGTH_MS + 1500);
        if (still) {
            screen.postDelayed(this::leave, 600);
            return;
        }
        name.at(0);
        // Counted from the first frame really drawn: the first load can hold the thread for a moment.
        long[] begin = {0};
        clock = ValueAnimator.ofFloat(0f, 1f);
        clock.setDuration(LENGTH_MS);
        clock.setInterpolator(null);
        clock.addUpdateListener(v -> {
            long now = SystemClock.uptimeMillis();
            if (begin[0] == 0) begin[0] = now;
            name.at(now - begin[0]);
        });
        clock.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                leave();
            }
        });
        // The first frame of the app can take a moment: start once the screen is laid out.
        screen.post(clock::start);
    }

    /** Fades out while the app behind settles into place; any key calls it early. */
    void leave() {
        if (leaving) return;
        leaving = true;
        if (clock != null) clock.cancel();
        View content = activity.findViewById(android.R.id.content);
        if (content != null) content.setAlpha(1f);
        if (content != null && !still) {
            content.setScaleX(1.03f);
            content.setScaleY(1.03f);
            content.animate().scaleX(1f).scaleY(1f).setDuration(450).setInterpolator(EASE).start();
        }
        name.animate().scaleX(1.03f).scaleY(1.03f).alpha(0f).setDuration(300).setInterpolator(EASE).start();
        screen.animate().alpha(0f).setStartDelay(still ? 0 : 60).setDuration(still ? 200 : 360).setInterpolator(EASE)
                .withEndAction(() -> {
                    ViewGroup parent = (ViewGroup) screen.getParent();
                    if (parent != null) parent.removeView(screen);
                }).start();
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    /** The line and the name, drawn for a moment of the opening (settled until {@link #at} is called). */
    private static final class NameView extends View {
        private final Drawable word;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;
        private float ms = LENGTH_MS;

        NameView(Context c) {
            super(c);
            dp = c.getResources().getDisplayMetrics().density;
            word = c.getDrawable(R.drawable.wordmark).mutate();
            line.setColor(c.getColor(R.color.lo_focus));
        }

        void at(long to) {
            ms = to;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = 44 * dp, w = h * word.getIntrinsicWidth() / word.getIntrinsicHeight();
            float cx = getWidth() / 2f, base = getHeight() / 2f + h / 2 + 10 * dp;
            float open = EASE.getInterpolation(clamp((ms - 60) / 480f)), close = BOTH.getInterpolation(clamp((ms - 860) / 420f));
            float rise = EASE.getInterpolation(clamp((ms - 330) / 560f));
            if (rise > 0) {
                float top = base - 10 * dp - h + (1 - rise) * (h + 10 * dp);
                int s = c.save();
                c.clipRect(0, 0, getWidth(), base);
                word.setBounds(Math.round(cx - w / 2), Math.round(top), Math.round(cx + w / 2), Math.round(top + h));
                word.setAlpha(Math.round(255 * rise));
                word.draw(c);
                c.restoreToCount(s);
            }
            float half = (2 * dp + (w / 2 + 26 * dp) * open) * (1 - close);
            if (close < 1) {
                line.setAlpha(Math.round(255 * clamp(ms / 120f) * (1 - close * close)));
                c.drawRoundRect(cx - half, base - 1 * dp, cx + half, base + 1 * dp, dp, dp, line);
            }
        }
    }
}
