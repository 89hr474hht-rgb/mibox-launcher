package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/** Vision's one focus mark: a thin edge going from cold to warm light, as at the rim of a lens. */
final class Edge extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius, width;

    Edge(Context c, float radiusDp) {
        width = 2.5f * Vision.dp(c);
        radius = radiusDp * Vision.dp(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        paint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                new int[]{Vision.COLD, Vision.IVORY, Vision.WARM}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float h = width / 2;
        c.drawRoundRect(b.left + h, b.top + h, b.right - h, b.bottom - h, radius, radius, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter f) {
        paint.setColorFilter(f);
    }

    @Override
    @SuppressWarnings("deprecation") // still abstract, so still to be answered
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    /** Smoked glass: nearly black, a hairline of light around it. */
    static GradientDrawable glass(Context c, float radiusDp, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * Vision.dp(c));
        g.setStroke(Math.max(1, Vision.px(c, 0.75f)), 0x2EF6F4EF);
        return g;
    }

    /** The edge while focused, nothing otherwise: for a view's foreground. */
    static Drawable onFocus(Context c, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, new Edge(c, radiusDp));
        return s;
    }
}
