package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/** Vision's one focus mark on a picture: an even ivory ring, with a halo of the picture's own colour when it has one. */
final class Edge extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius, width, out, dp;
    private int tone, alpha = 255;

    Edge(Context c, float radiusDp) {
        this(c, radiusDp, 0);
    }

    /** {@code outDp}: how far outside its bounds the ring goes, leaving a dark line between it and the picture. */
    Edge(Context c, float radiusDp, float outDp) {
        dp = Vision.dp(c);
        width = 2.5f * dp;
        out = outDp * dp;
        radius = radiusDp * dp + out;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(Vision.IVORY);
    }

    /** The halo's colour, 0 for none. */
    void tone(int rgb) {
        tone = rgb & 0xFFFFFF;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas c) {
        if (alpha == 0) return;
        Rect b = getBounds();
        if (tone != 0) {
            // Drawn under the ring only: the picture covers its middle.
            int strong = Math.round(0.62f * alpha) << 24 | tone;
            halo.setColor(alpha << 24 | tone);
            halo.setShadowLayer(26 * dp, 0, 8 * dp, strong);
            c.drawRoundRect(b.left, b.top, b.right, b.bottom, radius - out, radius - out, halo);
        }
        float h = width / 2 - out;
        c.drawRoundRect(b.left + h, b.top + h, b.right - h, b.bottom - h, radius - width / 2, radius - width / 2, paint);
    }

    @Override
    public void setAlpha(int a) {
        alpha = a;
        paint.setAlpha(a);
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

    /** A dark panel: one even colour, a hairline of light around it. */
    static GradientDrawable glass(Context c, float radiusDp, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * Vision.dp(c));
        g.setStroke(Math.max(1, Vision.px(c, 0.75f)), 0x1FFFFFFF);
        return g;
    }

    /** The ring while focused, nothing otherwise: for a view's foreground. */
    static Drawable onFocus(Context c, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, new Edge(c, radiusDp));
        return s;
    }
}
