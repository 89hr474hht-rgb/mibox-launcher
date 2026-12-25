package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * LaunchOS's opening: on black, a star lights up and stretches into a horizon, cold on one side and warm on the other
 * like light through a prism. The light spreads over the name from its middle while the letters draw together, the
 * name is mirrored on the floor, a last gleam crosses it, and the horizon goes out. 3.4 seconds, drawn, no video and
 * no blur: a few gradients and the letters' shapes, made once for the size. The same view plays in the settings, at any size.
 */
final class OpeningView extends View {
    static final long LENGTH_MS = 3400;
    private static final String NAME = "LaunchOS";
    private static final int COLD = 0xFF6FAEFF, WARM = 0xFFFF8A55;
    private static final Interpolator OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f), BOTH = new PathInterpolator(0.65f, 0f, 0.35f, 1f),
            SOFT = new PathInterpolator(0.33f, 0f, 0.2f, 1f);

    private final Paint text = new Paint(Paint.FILTER_BITMAP_FLAG), gleam = new Paint(Paint.FILTER_BITMAP_FLAG), glow = new Paint(Paint.DITHER_FLAG),
            star = new Paint(Paint.DITHER_FLAG), line = new Paint(), haze = new Paint(Paint.DITHER_FLAG), floor = new Paint(Paint.DITHER_FLAG);
    private final Matrix m = new Matrix();
    private final float[] x = new float[NAME.length() + 1];
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** The letters side by side, as shapes only: the paint they are drawn with gives them their light. */
    private Bitmap letters;
    private final Rect[] cut = new Rect[NAME.length()];
    private final RectF put = new RectF();
    private int pad, up;
    private Shader lit, shine;
    private float t, away, madeFor = -1, wide, u;

    /** The part of a 540-high screen that ever changes: the rest stays black, and is not drawn again. */
    private static final float TOP = 112, HIGH = 268;
    private final boolean band;

    /** The whole opening, black included, at the size of the view. */
    OpeningView(Context c) {
        this(c, false);
    }

    /** With band, only the strip of the screen where the light is; its parent fills the screen and is the black. */
    OpeningView(Context c, boolean band) {
        super(c);
        this.band = band;
        Typeface face = UiFonts.semibold(c);
        ink.setTypeface(face != null ? face : Typeface.DEFAULT_BOLD);
    }

    /** Where the opening is, from 0 to 1. */
    void at(float to) {
        t = to;
        invalidate();
    }

    /** How much of the black is left, from 255 to 0, this far into the leaving. */
    static int black(float share) {
        return alpha(1 - BOTH.getInterpolation(span(share, 0.36f, 1)));
    }

    /** From 0 to 1: the name draws nearer and goes, then the black, so that the name never lies over the home. */
    void leave(float share) {
        away = share;
        invalidate();
    }

    @Override
    protected void onMeasure(int ws, int hs) {
        if (!band) {
            super.onMeasure(ws, hs);
            return;
        }
        float unit = MeasureSpec.getSize(hs) / 540f;
        setMeasuredDimension(MeasureSpec.getSize(ws), Math.round(HIGH * unit));
        setTranslationY(Math.round(TOP * unit));
    }

    private static float span(float ms, float from, float to) {
        return Math.max(0, Math.min(1, (ms - from) / (to - from)));
    }

    private static int alpha(float share) {
        return Math.round(255 * Math.max(0, Math.min(1, share)));
    }

    /** Everything that depends on the size only: nothing is created while the opening plays. */
    private void make(float h) {
        madeFor = h;
        u = h / 540f;
        ink.setTextSize(80 * u);
        for (int i = 0; i <= NAME.length(); i++) x[i] = i == 0 ? 0 : ink.measureText(NAME, 0, i);
        wide = x[NAME.length()];
        shapes();
        Shader.TileMode clamp = Shader.TileMode.CLAMP;
        // One unit wide, scaled over the name as the light spreads: ivory inside, the prism's two colours at its edges.
        lit = new LinearGradient(-1, 0, 1, 0, new int[]{0x006FAEFF, COLD, Vision.IVORY, Vision.IVORY, WARM, 0x00FF8A55},
                new float[]{0, 0.17f, 0.36f, 0.64f, 0.83f, 1}, clamp);
        shine = new LinearGradient(-1, 0, 1, 0.35f, new int[]{0x00FFFFFF, 0xFFFFFFFF, 0x00FFFFFF}, null, clamp);
        text.setShader(lit);
        gleam.setShader(shine);
        glow.setShader(new RadialGradient(0, 0, 300 * u, new int[]{0x4D8FB4E6, 0x1F6A86B8, 0x00000000}, new float[]{0, 0.45f, 1}, clamp));
        star.setShader(new RadialGradient(0, 0, 46 * u, new int[]{0xFFFFFFFF, 0x66BFD8FF, 0x00000000}, new float[]{0, 0.16f, 1}, clamp));
        int[] prism = {0x006FAEFF, COLD, 0xFFFFFFFF, WARM, 0x00FF8A55};
        float[] at = {0, 0.24f, 0.5f, 0.76f, 1};
        line.setShader(new LinearGradient(-1, 0, 1, 0, prism, at, clamp));
        haze.setShader(new RadialGradient(0, 0, 1, new int[]{0x3CCFE0FF, 0x16CFE0FF, 0x00CFE0FF}, new float[]{0, 0.5f, 1}, clamp));
        floor.setShader(new LinearGradient(0, 0, 0, 62 * u, new int[]{0x99000000, 0xFF000000}, null, clamp));
    }

    /**
     * Draws the letters once. They change size on every frame of the opening, and Android would otherwise draw each
     * one's outline again at every size; a picture is only stretched, by the graphics chip.
     */
    private void shapes() {
        Paint.FontMetrics f = ink.getFontMetrics();
        pad = (int) Math.ceil(4 * u) + 1;
        up = (int) Math.ceil(-f.ascent) + pad;
        int high = up + (int) Math.ceil(f.descent) + pad, at = 0;
        for (int i = 0; i < NAME.length(); i++) {
            int w = (int) Math.ceil(ink.measureText(NAME, i, i + 1)) + 2 * pad;
            cut[i] = new Rect(at, 0, at + w, high);
            at += w;
        }
        letters = Bitmap.createBitmap(at, high, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(letters);
        for (int i = 0; i < NAME.length(); i++) c.drawText(NAME, i, i + 1, cut[i].left + pad, up, ink);
        letters.prepareToDraw();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = band ? getHeight() * 540 / HIGH : getHeight(), ms = t * LENGTH_MS, cx = w / 2;
        if (w == 0) return;
        if (madeFor != h) make(h);
        float gone = BOTH.getInterpolation(span(away, 0, 0.55f)), here = 1 - gone;
        if (!band) c.drawColor(black(away) << 24);
        float ground = h * 0.5f + 40 * u, base = ground - 17 * u;
        float born = OUT.getInterpolation(span(ms, 80, 520)), open = SOFT.getInterpolation(span(ms, 420, 1500)),
                light = SOFT.getInterpolation(span(ms, 640, 2000)), settle = OUT.getInterpolation(span(ms, 640, 2600)),
                out = BOTH.getInterpolation(span(ms, 2050, 2950)), sweep = BOTH.getInterpolation(span(ms, 2000, 2850));

        int all = c.save();
        if (band) c.translate(0, -TOP * u);
        float near = 0.965f + 0.035f * settle + 0.07f * gone;
        c.scale(near, near, cx, ground);

        // The light behind the name, as if it came up from under the horizon.
        int s = c.save();
        c.clipRect(-w, -h, 2 * w, ground);
        c.translate(cx, ground);
        c.scale(0.7f + 0.9f * open, 0.62f);
        glow.setAlpha(alpha(open * (1 - 0.45f * out) * here));
        c.drawRect(-300 * u, -300 * u, 300 * u, 0, glow);
        c.restoreToCount(s);

        if (light > 0) {
            m.setScale(wide * (0.06f + 1.75f * light), 1);
            m.postTranslate(cx, 0);
            lit.setLocalMatrix(m);
            float spread = 11 * u * (1 - settle);
            // On the floor first: the same letters upside down, sinking into black.
            s = c.save();
            c.clipRect(0, ground, w, ground + 62 * u);
            c.scale(1, -1, cx, ground);
            text.setAlpha(alpha(0.34f * light * here));
            name(c, text, cx, base, spread);
            c.restoreToCount(s);
            s = c.save();
            c.translate(0, ground);
            floor.setAlpha(alpha(here * 4));   // leaves last: it is what fades the reflection's lower edge
            c.drawRect(cx - wide, 0, cx + wide, 62 * u, floor);
            c.restoreToCount(s);

            text.setAlpha(alpha(here));
            name(c, text, cx, base, spread);
            if (sweep > 0 && sweep < 1) {
                m.setScale(54 * u, 54 * u);
                m.postTranslate(cx + (sweep * 2 - 1) * (wide / 2 + 60 * u), base - 28 * u);
                shine.setLocalMatrix(m);
                gleam.setAlpha(alpha(here));
                name(c, gleam, cx, base, spread);
            }
        }

        // The horizon, a hair of light with a little haze around it.
        float seen = born * (1 - out) * here, half = (10 + 520 * open) * u * (1 - 0.35f * out);
        if (seen > 0) {
            band(c, haze, cx, ground, half * 0.8f, 11 * u, seen * open);
            band(c, line, cx, ground, half, Math.max(0.6f, 1.1f * u), seen);
        }
        // The star it all comes from: bright, then swallowed by the horizon.
        float spark = born * (1 - 0.86f * open) * (1 - out) * here;
        if (spark > 0) {
            s = c.save();
            c.translate(cx, ground);
            float k = 0.35f + 0.65f * born + 0.9f * open;
            c.scale(k, k * (1 - 0.55f * open));
            star.setAlpha(alpha(spark));
            c.drawRect(-46 * u, -46 * u, 46 * u, 46 * u, star);
            c.restoreToCount(s);
        }
        c.restoreToCount(all);
    }

    /** A band of light made of a gradient one unit in size. */
    private static void band(Canvas c, Paint p, float cx, float y, float half, float thick, float alpha) {
        int s = c.save();
        c.translate(cx, y);
        c.scale(half, thick);
        p.setAlpha(alpha(alpha));
        c.drawRect(-1, -1, 1, 1, p);
        c.restoreToCount(s);
    }

    /** The name around cx, its letters this much further apart than they end. */
    private void name(Canvas c, Paint p, float cx, float base, float spread) {
        float tight = -2.6f * u, step = spread + tight, middle = (NAME.length() - 1) / 2f, left = cx - wide / 2;
        for (int i = 0; i < NAME.length(); i++) {
            float l = left + x[i] + (i - middle) * step - pad;
            put.set(l, base - up, l + cut[i].width(), base - up + cut[i].height());
            c.drawBitmap(letters, cut[i], put, p);
        }
    }
}
