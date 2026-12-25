package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.view.View;

import com.gathin.launchos.design.IconMotion;
import com.gathin.launchos.design.Motion;

/**
 * An icon drawn inside a button, making the shared gesture ({@link IconMotion}) that suits its picture when asked to:
 * the same as LiveIcon where the icon is not a view of its own ({@link LiveButton}), or where the view is the button
 * itself, whose background must keep still ({@link RoundButton}). Only the icon is drawn elsewhere: nothing is laid
 * out again, and nothing runs once the gesture is over.
 */
final class MovingIcon extends DrawableWrapper {
    private final IconMotion motion;
    private final float[] pose = new float[4];
    private ValueAnimator run;
    private boolean moving;

    private MovingIcon(Drawable icon, Rect size, IconMotion motion) {
        super(icon);   // which leaves the icon without a size
        this.motion = motion;
        setBounds(size);
    }

    /** icon: what the view made of res (its name says the gesture), or 0. */
    static MovingIcon of(View v, Drawable icon, int res) {
        return new MovingIcon(icon, icon.copyBounds(), res == 0 ? IconMotion.POP : IconMotion.of(v.getResources().getResourceEntryName(res)));
    }

    void play() {
        if (!Motion.on()) return;
        if (run == null) {
            run = ValueAnimator.ofFloat(0f, 1f).setDuration(IconMotion.LENGTH_MS);
            run.setInterpolator(null);
            run.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                moving = t < 1f;
                motion.pose(t, pose);
                invalidateSelf();
            });
        }
        run.start();
    }

    void stop() {
        if (run != null) run.cancel();
        moving = false;
    }

    @Override
    public void draw(Canvas c) {
        if (!moving) {
            super.draw(c);
            return;
        }
        Rect b = getBounds();
        c.save();
        c.translate(pose[0] * b.width(), pose[1] * b.height());
        c.rotate(pose[3], b.exactCenterX(), b.exactCenterY());
        c.scale(pose[2], pose[2], b.exactCenterX(), b.exactCenterY());
        super.draw(c);
        c.restore();
    }
}
