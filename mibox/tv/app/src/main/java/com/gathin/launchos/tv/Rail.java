package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.gathin.launchos.design.Motion;

/**
 * The main screen's navigation, along the left edge: icons at rest; while the remote is on it, it opens, the names come
 * out one after the other and the page steps back under a shade. Main thread only.
 */
public final class Rail extends LinearLayout {
    private final int closed, open;
    private View shade;
    private boolean out;
    private float at;
    private ValueAnimator move;

    public Rail(Context c, AttributeSet attrs) {
        super(c, attrs);
        closed = getResources().getDimensionPixelSize(R.dimen.rail_width);
        open = getResources().getDimensionPixelSize(R.dimen.rail_open);
    }

    void setShade(View v) {
        shade = v;
        v.forceHasOverlappingRendering(false);   // one plain gradient: faded without a layer of its own
        apply(at);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        apply(0);
    }

    /** Follows the focus: open while it is on the rail. */
    void open(boolean on) {
        if (on == out) return;
        out = on;
        if (move != null) move.cancel();
        width(on ? open : closed);
        if (!Motion.on()) {
            apply(on ? 1 : 0);
            return;
        }
        move = ValueAnimator.ofFloat(at, on ? 1 : 0).setDuration(on ? 260 : 160);
        move.setInterpolator(Motion.ENTER);
        move.addUpdateListener(a -> apply((float) a.getAnimatedValue()));
        move.start();
    }

    /** Its size changes once, at the start: a size that changed at every step laid the whole screen out each time. */
    private void width(int px) {
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp == null || lp.width == px) return;
        lp.width = px;
        setLayoutParams(lp);
    }

    private void apply(float p) {
        at = p;
        if (shade != null) {
            shade.setAlpha(p);
            shade.setVisibility(p > 0 ? VISIBLE : INVISIBLE);
        }
        int n = 0;
        for (int i = 0; i < getChildCount(); i++) {
            if (!(getChildAt(i) instanceof LinearLayout)) continue;
            View name = ((ViewGroup) getChildAt(i)).getChildAt(1);
            float own = Math.max(0, Math.min(1, p * 1.6f - n++ * 0.1f));
            name.setAlpha(own);
            name.setTranslationX((own - 1) * Ui.dp(getContext(), 14));
        }
    }
}
