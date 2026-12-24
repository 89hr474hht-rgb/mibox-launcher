package com.gathin.launchos.tv;

import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import com.gathin.launchos.design.Motion;

/** A card taking the focus: it comes forward from its foot with a slight spring, at once when animations are off. */
final class Lift {
    static final float SCALE = 1.08f;
    private static final Interpolator SPRING = new PathInterpolator(0.2f, 0.9f, 0.3f, 1.12f);

    private Lift() {
    }

    static void card(View frame, boolean focused) {
        float s = focused ? SCALE : 1f;
        frame.setPivotY(frame.getHeight());
        frame.setPivotX(frame.getWidth() / 2f);
        if (Motion.on()) {
            frame.animate().scaleX(s).scaleY(s).setDuration(Motion.MEDIUM).setInterpolator(focused ? SPRING : Motion.ENTER)
                    .start();
        } else {
            frame.setScaleX(s);
            frame.setScaleY(s);
        }
    }
}
