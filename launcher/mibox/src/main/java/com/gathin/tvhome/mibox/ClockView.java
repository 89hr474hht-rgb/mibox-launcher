package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import com.gathin.launchos.design.Motion;

/**
 * The time in the chosen face ({@link Vision#FACE}), measured to its ink: the figures start exactly where the view does,
 * each takes its own width, and the colon sits at their middle. A figure that changes rolls: the old one
 * leaves upwards while the new one rises into its place. Nothing is drawn between two minutes.
 */
@SuppressLint("ViewConstructor")
final class ClockView extends View {
    private static final long ROLL_MS = 620, STAGGER_MS = 80;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect ink = new Rect();
    private final float tight, colon, colonUp;
    private final int cap;
    private String now = "", before = "";
    private long rolling;

    ClockView(Context c, float dp, int color) {
        super(c);
        String face = Vision.get(c, Vision.FACE);
        Typeface t = UiFonts.clock(c, face);
        if (t != null) p.setTypeface(t);
        p.setFontFeatureSettings("pnum, lnum");
        p.setTextSize(dp * scale(face) * Vision.dp(c));
        p.setColor(color);
        // How close the figures stand: large ones want less air than the font gives them.
        tight = "large".equals(face) ? 0.965f : "elegante".equals(face) ? 0.99f : "compacte".equals(face) ? 0.98f : 0.95f;
        p.getTextBounds("0", 0, 1, ink);
        cap = ink.height();
        float middle = ink.exactCenterY();
        p.getTextBounds(":", 0, 1, ink);
        colonUp = middle - ink.exactCenterY();
        colon = ink.width() + p.getTextSize() * 0.16f;
        setContentDescription("");
    }

    /** Each face's size for the same height of figure. */
    private static float scale(String face) {
        return "large".equals(face) ? 0.98f : "compacte".equals(face) ? 1.16f : "elegante".equals(face) ? 1.02f : 1f;
    }

    void shadow() {
        p.setShadowLayer(18 * Vision.dp(getContext()), 0, 2 * Vision.dp(getContext()), 0x59000000);
    }

    void set(String time) {
        if (time.equals(now)) return;
        before = now;
        now = time;
        setContentDescription(time);
        boolean roll = before.length() == now.length() && isShown() && Vision.moves(getContext());
        rolling = roll ? SystemClock.uptimeMillis() : 0;
        requestLayout();
        invalidate();
    }

    private float width(char c) {
        return c == ':' ? colon : p.measureText(String.valueOf(c)) * tight;
    }

    /** The empty side of the first figure, which the view leaves out. */
    private float start(String s) {
        if (s.isEmpty()) return 0;
        p.getTextBounds(s, 0, 1, ink);
        return ink.left;
    }

    @Override
    protected void onMeasure(int ws, int hs) {
        float w = 0;
        for (int i = 0; i < now.length(); i++) w += width(now.charAt(i));
        setMeasuredDimension((int) Math.ceil(w), cap + Math.round(2 * Vision.dp(getContext())));
    }

    @Override
    protected void onDraw(Canvas c) {
        float y = cap + Vision.dp(getContext()), x = -start(now), was = -start(before);
        long t = rolling == 0 ? Long.MAX_VALUE : SystemClock.uptimeMillis() - rolling;
        int rank = 0;
        boolean more = false;
        int[] order = new int[now.length()];
        for (int i = now.length() - 1; i >= 0; i--) if (rolling != 0 && before.charAt(i) != now.charAt(i)) order[i] = ++rank;
        int alpha = p.getAlpha();
        // The figures that stay glide to their new place when a neighbour got wider or narrower.
        float slid = rolling == 0 ? 1 : Motion.ENTER.getInterpolation(Math.min(1, t / (float) ROLL_MS));
        for (int i = 0; i < now.length(); i++) {
            float place = x;
            if (slid < 1) x = was + (place - was) * slid;
            char k = now.charAt(i);
            if (k == ':') {
                p.getTextBounds(":", 0, 1, ink);
                c.drawText(":", x + (colon - ink.width()) / 2 - ink.left + p.getTextSize() * 0.02f, y + colonUp, p);
            } else if (order[i] == 0) {
                c.drawText(now, i, i + 1, x, y, p);
            } else {
                float f = Math.max(0, Math.min(1, (t - (order[i] - 1) * STAGGER_MS) / (float) ROLL_MS));
                if (f < 1) more = true;
                float out = Motion.MOVE.getInterpolation(Math.min(1, f * 1.5f)), in = Motion.ENTER.getInterpolation(f), travel = cap * 0.62f;
                if (out < 1) {
                    p.setAlpha(Math.round(alpha * (1 - out)));
                    c.drawText(before, i, i + 1, x, y - out * travel, p);
                }
                p.setAlpha(Math.round(alpha * Math.min(1, f * 2)));
                c.drawText(now, i, i + 1, x, y + (1 - in) * travel, p);
                p.setAlpha(alpha);
            }
            x = place + width(k);
            if (rolling != 0) was += width(before.charAt(i));
        }
        if (more) postInvalidateOnAnimation();
        else rolling = 0;
    }
}
