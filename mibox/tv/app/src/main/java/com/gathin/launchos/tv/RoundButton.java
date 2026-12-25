package com.gathin.launchos.tv;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ImageView;

/**
 * A round button that is only an icon (the star, the player's controls): its icon makes its gesture when the remote
 * reaches it, while the button itself keeps still, or grows as the others do.
 */
public final class RoundButton extends ImageView {
    private MovingIcon icon;
    private int shown;
    private boolean lit;

    public RoundButton(Context c, AttributeSet a) {
        super(c, a);
        wrap(a.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "src", 0));
    }

    @Override
    public void setImageResource(int res) {
        if (res == shown) return;   // the player says it again at every change of state
        super.setImageResource(res);
        wrap(res);
    }

    private void wrap(int res) {
        if (icon != null) icon.stop();
        shown = res;
        icon = getDrawable() == null ? null : MovingIcon.of(this, getDrawable(), res);
        if (icon != null) setImageDrawable(icon);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        boolean now = isFocused();
        if (now && !lit && icon != null && isShown()) icon.play();
        lit = now;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (icon != null) icon.stop();
        super.onDetachedFromWindow();
    }
}
