package com.gathin.tvhome.mibox;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A line of names with one pill under the chosen one. The pill slides from name to name instead of jumping, ivory while
 * the remote is on the line and a faint grey once it has left.
 */
@SuppressLint("ViewConstructor")
final class Tabs extends LinearLayout {
    private static final int REST = 0x29FFFFFF;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator mix = new ArgbEvaluator();
    private float left, right, fromLeft, fromRight;
    private int color = REST, fromColor;
    private boolean placed;
    private View on;
    private ValueAnimator slide;

    Tabs(Context c) {
        super(c);
        setGravity(Gravity.CENTER_VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);
    }

    TextView add(String name, Object tag, float size) {
        Context c = getContext();
        TextView v = Vision.text(c, name, size, Vision.IVORY, true);
        int x = Vision.px(c, 16), y = Vision.px(c, 8);
        v.setPadding(x, y, x, y);
        v.setFocusable(true);
        v.setClickable(true);
        v.setTag(tag);
        v.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {android.R.attr.state_selected}, {}},
                new int[]{0xFF101216, Vision.IVORY, Vision.IVORY_3}));
        addView(v);
        return v;
    }

    /** The name the pill goes to. */
    void choose(View v) {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setSelected(getChildAt(i) == v);
        on = v;
        go();
    }

    /** Android tells a line that it gains the focus, not that it loses it to another branch: the window says both. */
    private final android.view.ViewTreeObserver.OnGlobalFocusChangeListener moved = (was, now) -> {
        View c = getFocusedChild();
        if (hasFocus() && c != null) on = c;
        // Passed over on the way to somewhere else: back under the one chosen.
        else for (int i = 0; i < getChildCount(); i++) if (getChildAt(i).isSelected()) on = getChildAt(i);
        go();
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalFocusChangeListener(moved);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalFocusChangeListener(moved);
        super.onDetachedFromWindow();
    }

    private void go() {
        if (on == null || on.getWidth() == 0) return;
        float l = on.getLeft(), r = on.getRight();
        int to = hasFocus() ? Vision.IVORY : REST;
        if (slide != null) slide.cancel();
        if (!placed || !Vision.moves(getContext())) {
            placed = true;
            left = l;
            right = r;
            color = to;
            invalidate();
            return;
        }
        if (l == left && r == right && to == color) return;
        fromLeft = left;
        fromRight = right;
        fromColor = color;
        slide = ValueAnimator.ofFloat(0f, 1f).setDuration(280);
        slide.setInterpolator(null);
        slide.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            // The leading side goes ahead and the other follows: the pill stretches on its way.
            float ahead = com.gathin.launchos.design.Motion.ENTER.getInterpolation(Math.min(1, t * 1.35f)), behind = com.gathin.launchos.design.Motion.ENTER.getInterpolation(t);
            boolean forward = l >= fromLeft;
            left = fromLeft + (l - fromLeft) * (forward ? behind : ahead);
            right = fromRight + (r - fromRight) * (forward ? ahead : behind);
            color = (int) mix.evaluate(Math.min(1, t * 2), fromColor, to);
            invalidate();
        });
        slide.start();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!placed) go();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!placed || on == null) return;
        paint.setColor(color);
        float h = on.getHeight() / 2f;
        c.drawRoundRect(left, on.getTop(), right, on.getBottom(), h, h, paint);
    }
}
