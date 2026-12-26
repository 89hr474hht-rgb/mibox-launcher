package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * LaunchOS's opening, drawn on its sound: a chord of seven strings that swells for 1.8 seconds and then rings out. On
 * black, seven strings of light are drawn one after another, the low ones first, and tremble as they sound. They gather
 * into one bright line, which opens like an eye as the chord reaches its height: "Vision" stands in the light, wide
 * but not crowding the screen, and "LaunchOS" settles above it while the glow follows the sound down.
 * No video and no blur: a few gradients and the words' shapes, made once for the size. The same view plays in the
 * settings, at any size.
 */
final class OpeningView extends View {
    static final long LENGTH_MS = 3600;
    /** Where it starts: the light edition goes straight to the name, without the strings or the glow. */
    static final float FROM = Light.ON ? 1400f / LENGTH_MS : 0;
    private static final int COLD = 0xFF6FAEFF, WARM = 0xFFFF8A55;
    private static final Interpolator OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f), BOTH = new PathInterpolator(0.65f, 0f, 0.35f, 1f),
            SOFT = new PathInterpolator(0.33f, 0f, 0.2f, 1f);
    /** How loud the opening's sound is, every 200 ms, its height being 1. */
    private static final float[] LOUD = {0, 0, 0.02f, 0.07f, 0.2f, 0.42f, 0.62f, 0.78f, 0.9f, 1, 0.88f, 0.74f, 0.64f, 0.53f, 0.43f, 0.37f, 0.29f, 0.22f, 0.16f};
    private static final int STRINGS = 7, STEPS = 28;

    private final Paint text = new Paint(Paint.FILTER_BITMAP_FLAG), gleam = new Paint(Paint.FILTER_BITMAP_FLAG), small = new Paint(Paint.FILTER_BITMAP_FLAG),
            cold = new Paint(Paint.DITHER_FLAG), warm2 = new Paint(Paint.DITHER_FLAG), light = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix m = new Matrix();
    private final float[] mesh = new float[(STEPS + 1) * 4];
    private Bitmap word, name, string;
    private float wordBase, nameBase, tall;
    private Shader lit, shine;
    private float t, away, madeFor = -1, u;

    /** The part of a 540-high screen that ever changes: the rest stays black, and is not drawn again. */
    private static final float TOP = 70, HIGH = 400;
    private final boolean band;

    /** The whole opening, black included, at the size of the view. */
    OpeningView(Context c) {
        this(c, false);
    }

    /** With band, only the strip of the screen where the light is; its parent fills the screen and is the black. */
    OpeningView(Context c, boolean band) {
        super(c);
        this.band = band;
        warm = band;
        light.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
    }

    /** Until the first {@link #at}: everything is drawn once under black, so that the graphics chip has it all ready. */
    private boolean warm;

    /** Where the opening is, from 0 to 1. */
    void at(float to) {
        warm = false;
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

    /** How loud the sound is at this moment of the opening. */
    static float loud(float ms) {
        float at = Math.max(0, Math.min(LOUD.length - 1.001f, ms / 200));
        int i = (int) at;
        return LOUD[i] + (LOUD[i + 1] - LOUD[i]) * (at - i);
    }

    /** Everything that depends on the size only: nothing is created while the opening plays. */
    private void make(float h) {
        madeFor = h;
        u = h / 540f;
        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setTypeface(UiFonts.opening(getContext()));
        ink.setTextSize(150 * u);
        ink.setLetterSpacing(-0.012f);
        android.graphics.Rect v = new android.graphics.Rect();
        ink.getTextBounds("V", 0, 1, v);
        tall = v.height();
        word = shape(ink, "Vision");
        wordBase = base(ink);
        Typeface face = UiFonts.semibold(getContext());
        ink.setTypeface(face != null ? face : Typeface.DEFAULT_BOLD);
        ink.setTextSize(24 * u);
        ink.setLetterSpacing(0.03f);
        name = shape(ink, "LaunchOS");
        nameBase = base(ink);
        small.setColor(Vision.IVORY);

        Shader.TileMode clamp = Shader.TileMode.CLAMP;
        // Ivory inside, the prism's two colours at the ends; one unit wide, stretched as the light spreads over the word.
        lit = new LinearGradient(-1, 0, 1, 0, new int[]{COLD, 0xFFDCE8FA, Vision.IVORY, Vision.IVORY, 0xFFFFE3D2, WARM},
                new float[]{0, 0.2f, 0.36f, 0.64f, 0.8f, 1}, clamp);
        shine = new LinearGradient(-1, 0, 1, 0.35f, new int[]{0x00FFFFFF, 0xE6FFFFFF, 0x00FFFFFF}, null, clamp);
        text.setShader(lit);
        gleam.setShader(shine);
        cold.setShader(new RadialGradient(0, 0, 1, new int[]{0x6B3E78D8, 0x2E2B559C, 0x0A162C54, 0}, new float[]{0, 0.38f, 0.72f, 1}, clamp));
        warm2.setShader(new RadialGradient(0, 0, 1, new int[]{0x5CE0703C, 0x269C4A26, 0x08542612, 0}, new float[]{0, 0.38f, 0.72f, 1}, clamp));

        // One string of light, seen close: a bright thread in a soft glow, cold at one end and warm at the other.
        int w = 256, high = 48;
        int[] px = new int[w * high];
        for (int x = 0; x < w; x++) {
            float at = x / (w - 1f), end = (float) Math.pow(Math.sin(Math.PI * at), 0.75);
            int rgb = at < 0.5f ? Scenes.mix(COLD & 0xFFFFFF, 0xFFFFFF, at * 2) : Scenes.mix(0xFFFFFF, WARM & 0xFFFFFF, at * 2 - 1);
            for (int y = 0; y < high; y++) {
                float d = (y + 0.5f - high / 2f) / (high / 2f);
                float glow = (float) (Math.exp(-d * d * 260) + 0.17 * Math.exp(-d * d * 9) * (1 - d * d));
                px[y * w + x] = alpha(end * glow) << 24 | rgb;
            }
        }
        string = Bitmap.createBitmap(px, w, high, Bitmap.Config.ARGB_8888);
        string.prepareToDraw();
    }

    private float base(Paint ink) {
        return (float) Math.ceil(-ink.getFontMetrics().ascent) + pad();
    }

    private int pad() {
        return (int) Math.ceil(4 * u) + 1;
    }

    /** A word drawn once, as a shape only: Android would otherwise draw its outline again at each size it passes through. */
    private Bitmap shape(Paint ink, String s) {
        Bitmap b = Bitmap.createBitmap((int) Math.ceil(ink.measureText(s)) + 2 * pad(), (int) Math.ceil(base(ink) + ink.getFontMetrics().descent) + pad(), Bitmap.Config.ALPHA_8);
        new Canvas(b).drawText(s, pad(), base(ink), ink);
        b.prepareToDraw();
        return b;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = band ? getHeight() * 540 / HIGH : getHeight(), ms = warm ? 1750 : t * LENGTH_MS, cx = w / 2;
        if (w == 0) return;
        if (madeFor != h) make(h);
        float gone = BOTH.getInterpolation(span(away, 0, 0.55f)), here = 1 - gone, loud = loud(ms);
        if (!band) c.drawColor(black(away) << 24);
        float cy = h * 0.5f + 12 * u, gather = BOTH.getInterpolation(span(ms, 620, 1480)), open = OUT.getInterpolation(span(ms, 1420, 2500)),
                settle = OUT.getInterpolation(span(ms, 1420, 3500)), reach = (tall / 2 + 22 * u);

        int all = c.save();
        if (band) c.translate(0, -TOP * u);
        c.scale(1 + 0.06f * gone, 1 + 0.06f * gone, cx, cy);

        // The glow swells and falls with the chord, cold on one side, warm on the other; a little of it stays.
        float glow = (0.8f * loud + 0.3f * settle) * here;
        if (glow > 0.01f && !Light.ON) {
            pool(c, cold, cx - 125 * u, cy, 330 * u, 160 * u, glow);
            pool(c, warm2, cx + 125 * u, cy, 330 * u, 160 * u, glow);
        }

        if (open > 0) {
            int s = c.save();
            c.clipRect(0, cy - reach * open, w, cy + reach * open);
            float near = 1.07f - 0.07f * settle;
            c.scale(near, near, cx, cy);
            float x = cx - word.getWidth() / 2f, y = cy + tall / 2 - wordBase;
            m.setScale(word.getWidth() * (0.42f + 0.34f * settle), 1);
            m.postTranslate(cx - x, 0);
            lit.setLocalMatrix(m);
            text.setAlpha(alpha(here));
            c.save();
            c.translate(x, y);
            c.drawBitmap(word, 0, 0, text);
            float sweep = BOTH.getInterpolation(span(ms, 2350, 3300));
            if (sweep > 0 && sweep < 1 && !Light.ON) {
                m.setScale(90 * u, 90 * u);
                m.postTranslate(-120 * u + sweep * (word.getWidth() + 240 * u), wordBase - tall / 2);
                shine.setLocalMatrix(m);
                gleam.setAlpha(alpha(here));
                c.drawBitmap(word, 0, 0, gleam);
            }
            c.restore();
            c.restoreToCount(s);
        }

        float title = OUT.getInterpolation(span(ms, 1950, 2900));
        if (title > 0) {
            small.setAlpha(alpha(0.86f * title * here));
            c.drawBitmap(name, cx - name.getWidth() / 2f, cy - tall / 2 - (34 - 10 * (1 - title)) * u - nameBase, small);
        }

        for (int i = 0; i < STRINGS && !Light.ON; i++) string(c, i, ms, cx, cy, gather, open, reach, here);
        c.restoreToCount(all);
        if (warm) c.drawColor(0xFF000000);
    }

    /** One string, 0 being the lowest note: drawn, trembling, gathered with the others, then an edge of the light that opens. */
    private void string(Canvas c, int i, float ms, float cx, float cy, float gather, float open, float reach, float here) {
        float place = i - (STRINGS - 1) / 2f, side = -place / ((STRINGS - 1) / 2f);   // the low notes lie at the bottom
        float drawn = SOFT.getInterpolation(span(ms, 120 + 85 * i, 900 + 85 * i));
        boolean edge = i == 0 || i == STRINGS - 1;
        float seen = drawn * here * (0.72f + 0.28f * gather) * (1 - span(ms, edge ? 1750 : 1480, edge ? 2550 : 1900));
        if (seen <= 0.004f) return;
        float half = (edge ? 380 : 360) * u * (0.25f + 0.75f * drawn), thick = (14 - 0.9f * i) * u;
        float y = cy + side * (33 * u * (STRINGS - 1) / 2f * (1 - gather) + reach * open);
        float shake = (15 - 1.3f * i) * u * drawn * (1 - gather) * (1 - gather), second = ms / 1000;
        int bends = 2 + i % 3;
        double beat = Math.cos(2 * Math.PI * (2.1 + 0.42 * i) * second + i * 1.7), slow = Math.sin(2 * Math.PI * 0.9 * second + i);
        for (int k = 0; k <= STEPS; k++) {
            double at = (double) k / STEPS;
            float bend = (float) (shake * (Math.sin(Math.PI * bends * at) * beat + 0.5 * Math.sin(Math.PI * at) * slow));
            float x = cx + half * (float) (2 * at - 1);
            int up = 2 * k, low = 2 * (STEPS + 1 + k);
            mesh[up] = mesh[low] = x;
            mesh[up + 1] = y + bend - thick;
            mesh[low + 1] = y + bend + thick;
        }
        light.setAlpha(alpha(seen));
        c.drawBitmapMesh(string, STEPS, 1, mesh, 0, null, 0, light);
    }

    /** A pool of light, wider than high, made of a gradient one unit in size. */
    private static void pool(Canvas c, Paint p, float x, float y, float wide, float high, float alpha) {
        int s = c.save();
        c.translate(x, y);
        c.scale(wide, high);
        p.setAlpha(alpha(alpha));
        c.drawRect(-1, -1, 1, 1, p);
        c.restoreToCount(s);
    }
}
