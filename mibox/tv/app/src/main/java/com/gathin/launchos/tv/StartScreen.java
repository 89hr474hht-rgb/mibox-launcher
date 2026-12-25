package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * The start-up screen, shown over the activity's window when the app is opened from the launcher (not when coming
 * back to it). It answers LaunchOS's own opening, shorter and without a sound: the app's mark lights up, a horizon
 * opens under it, and the light spreads over "LaunchOS TV" from its middle. {@link #LENGTH_MS} in all, one animator; MainActivity calls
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

    /** The mark, the horizon and the name, drawn for a moment of the opening (settled until {@link #at} is called). */
    private static final class NameView extends View {
        private final Drawable word, mark;
        private final Paint line = new Paint(), mask = new Paint();
        private final Matrix m = new Matrix();
        private final Shader spread;
        private final float dp;
        private float ms = LENGTH_MS;

        NameView(Context c) {
            super(c);
            dp = c.getResources().getDisplayMetrics().density;
            word = c.getDrawable(R.drawable.wordmark).mutate();
            mark = c.getDrawable(R.drawable.tv_mark).mutate();
            // Both one unit wide, scaled where they are drawn.
            line.setShader(new LinearGradient(-1, 0, 1, 0, new int[]{0x006FAEFF, 0xFF6FAEFF, 0xFFFFFFFF, 0xFFFF8A55, 0x00FF8A55},
                    new float[]{0, 0.24f, 0.5f, 0.76f, 1}, Shader.TileMode.CLAMP));
            spread = new LinearGradient(-1, 0, 1, 0, new int[]{0, 0xFF000000, 0xFF000000, 0}, new float[]{0, 0.35f, 0.65f, 1}, Shader.TileMode.CLAMP);
            mask.setShader(spread);
            mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        void at(long to) {
            ms = to;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = 40 * dp, w = h * word.getIntrinsicWidth() / word.getIntrinsicHeight(), cx = getWidth() / 2f, cy = getHeight() / 2f;
            float born = EASE.getInterpolation(clamp(ms / 520f)), open = EASE.getInterpolation(clamp((ms - 200) / 700f)),
                    light = EASE.getInterpolation(clamp((ms - 260) / 800f)), out = BOTH.getInterpolation(clamp((ms - 900) / 520f));
            // The mark's drawing leaves a quarter of its square empty on each side.
            float side = 150 * dp * (0.92f + 0.08f * born), my = cy - 44 * dp;
            mark.setBounds(Math.round(cx - side / 2), Math.round(my - side / 2), Math.round(cx + side / 2), Math.round(my + side / 2));
            mark.setAlpha(Math.round(255 * clamp(ms / 340f)));
            mark.draw(c);

            float top = cy + 32 * dp;
            if (light > 0) {
                int s = c.saveLayer(cx - w / 2, top, cx + w / 2, top + h, null);
                word.setBounds(Math.round(cx - w / 2), Math.round(top), Math.round(cx + w / 2), Math.round(top + h));
                word.draw(c);
                m.setScale(w * (0.05f + 1.65f * light), 1);
                m.postTranslate(cx, 0);
                spread.setLocalMatrix(m);
                c.drawRect(cx - w / 2, top, cx + w / 2, top + h, mask);
                c.restoreToCount(s);
            }
            if (open > 0 && out < 1) {
                int s = c.save();
                c.translate(cx, top + h + 20 * dp);
                c.scale((w * 0.75f) * open * (1 - 0.4f * out), 0.9f * dp);
                line.setAlpha(Math.round(255 * open * (1 - out)));
                c.drawRect(-1, -1, 1, 1, line);
                c.restoreToCount(s);
            }
        }
    }
}
