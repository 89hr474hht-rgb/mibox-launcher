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
        if (!Motion.on()) {
            apply(on ? 1 : 0);
            return;
        }
        move = ValueAnimator.ofFloat(at, on ? 1 : 0).setDuration(on ? 300 : 200);
        move.setInterpolator(Motion.ENTER);
        move.addUpdateListener(a -> apply((float) a.getAnimatedValue()));
        move.start();
    }

    private void apply(float p) {
        at = p;
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null) {
            lp.width = Math.round(closed + (open - closed) * p);
            setLayoutParams(lp);
        }
        if (shade != null) shade.setAlpha(p);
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
