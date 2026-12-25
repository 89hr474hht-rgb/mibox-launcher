package com.gathin.launchos.design;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.widget.ImageView;

/**
 * An icon that answers the remote: when it, or the button it stands in (duplicateParentState), takes the focus, it makes
 * the {@link IconMotion} that suits its picture, once. Nothing runs at rest, nor when Android's animations are off.
 */
public class LiveIcon extends ImageView {
    private final float[] pose = new float[4];
    private IconMotion motion = IconMotion.POP;
    private ValueAnimator run;
    private boolean lit, still;

    public LiveIcon(Context c) {
        this(c, null);
    }

    public LiveIcon(Context c, AttributeSet a) {
        super(c, a);
        int res = a == null ? 0 : a.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "src", 0);
        if (res != 0) motion = motion(res);
    }

    @Override
    public void setImageResource(int res) {
        super.setImageResource(res);
        if (res != 0) motion = motion(res);
    }

    private IconMotion motion(int res) {
        return IconMotion.of(getResources().getResourceEntryName(res));
    }

    /** Switches the gestures off for this icon: the app's own setting, on top of Android's. */
    public void still(boolean s) {
        still = s;
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        boolean now = false;
        for (int s : getDrawableState()) if (s == android.R.attr.state_focused) now = true;
        if (now && !lit) play();
        lit = now;
    }

    public void play() {
        if (still || !Motion.on() || !isShown()) return;
        if (run == null) {
            run = ValueAnimator.ofFloat(0f, 1f).setDuration(IconMotion.LENGTH_MS);
            run.setInterpolator(null);
            run.addUpdateListener(a -> at((float) a.getAnimatedValue()));
            run.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator a) {
                    at(0f);
                }
            });
        }
        run.start();
    }

    private void at(float t) {
        motion.pose(t, pose);
        setTranslationX(pose[0] * getWidth());
        setTranslationY(pose[1] * getHeight());
        setScaleX(pose[2]);
        setScaleY(pose[2]);
        setRotation(pose[3]);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (run != null) run.cancel();
        super.onDetachedFromWindow();
    }
}
