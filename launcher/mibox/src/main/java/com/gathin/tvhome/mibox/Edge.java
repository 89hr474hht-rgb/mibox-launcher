package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/** Vision's one focus mark on a picture: an even ivory ring, with a halo of the picture's own colour when it has one. */
final class Edge extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), halo = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF around = new RectF();
    /** How far the halo reaches, and how much smaller than the screen it is kept: a blur has no detail to lose. */
    private static final int REACH = 48, SMALL = 4;
    /** The last halo's shape, without its colour: every card of the row is the same size. */
    private static Bitmap glow;
    private static String glowFor = "";
    private final float radius, width, out, dp;
    private int tone, alpha = 255;
    private boolean light = true, line = true;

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

    /** Only one of the two: the halo, which goes under the pictures, or the ring, which goes over them. */
    Edge only(boolean halo) {
        light = halo;
        line = !halo;
        return this;
    }

    /** The halo's colour, 0 for none. */
    void tone(int rgb) {
        if (tone == (rgb & 0xFFFFFF)) return;
        tone = rgb & 0xFFFFFF;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas c) {
        if (alpha == 0) return;
        Rect b = getBounds();
        if (light && tone != 0) {
            // Drawn under the ring only: the picture covers its middle.
            halo.setColor(Math.round(0.62f * alpha) << 24 | tone);
            around.set(b.left - REACH * dp, b.top - REACH * dp, b.right + REACH * dp, b.bottom + REACH * dp);
            c.drawBitmap(glow(b.width(), b.height(), radius - out, dp), null, around, halo);
        }
        if (!line) return;
        float h = width / 2 - out;
        c.drawRoundRect(b.left + h, b.top + h, b.right - h, b.bottom - h, radius - width / 2, radius - width / 2, paint);
    }

    /** Blurred once and then only stretched and coloured: blurring it on every frame of the focus's move is slow. */
    private static Bitmap glow(int w, int h, float round, float dp) {
        String key = w + "x" + h + "/" + round;
        if (glow != null && key.equals(glowFor)) return glow;
        float reach = REACH * dp;
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round((w + 2 * reach) / SMALL)), Math.max(1, Math.round((h + 2 * reach) / SMALL)), Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(b);
        c.scale(1f / SMALL, 1f / SMALL);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setMaskFilter(new BlurMaskFilter(26 * dp, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(reach, reach + 8 * dp, reach + w, reach + 8 * dp + h, round, round, p);
        glow = b;
        glowFor = key;
        return b;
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
