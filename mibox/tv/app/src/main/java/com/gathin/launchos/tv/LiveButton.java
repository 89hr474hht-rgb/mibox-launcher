package com.gathin.launchos.tv;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.widget.TextView;

/** A button, chip or sheet line whose icon (drawableStart) makes its gesture when the remote reaches it. */
public final class LiveButton extends TextView {
    // Without first values: TextView's own constructor already calls drawableStateChanged.
    private MovingIcon icon;
    private boolean lit;

    public LiveButton(Context c, AttributeSet a) {
        super(c, a);
        wrap(a.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "drawableStart", 0));
    }

    @Override
    public void setCompoundDrawablesRelativeWithIntrinsicBounds(int start, int top, int end, int bottom) {
        super.setCompoundDrawablesRelativeWithIntrinsicBounds(start, top, end, bottom);
        wrap(start);
    }

    private void wrap(int res) {
        if (icon != null) icon.stop();
        Drawable[] d = getCompoundDrawablesRelative();
        icon = d[0] == null ? null : MovingIcon.of(this, d[0], res);
        if (icon != null) setCompoundDrawablesRelative(icon, d[1], d[2], d[3]);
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
