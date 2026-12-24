package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * LaunchOS's volume bar, drawn in one view: six styles, each following the level on a spring. It asks for a frame only
 * while the level, or the bar itself, is moving. Used over the apps by VolumeBar and as the settings page's preview.
 */
@SuppressLint("ViewConstructor")
final class BarView extends View {
    /** How the bar is set, read once each time it comes up. */
    static final class Look {
        final String style, place, move;
        final float size, glass, alpha;
        final boolean name;
        final int accent;

        Look(Context c, String style) {
            this.style = style;
            place = Vision.get(c, Vision.BAR_PLACE);
            move = Vision.get(c, Vision.BAR_MOVE);
            String s = Vision.get(c, Vision.BAR_SIZE);
            size = "petite".equals(s) ? 0.82f : "grande".equals(s) ? 1.22f : 1f;
            glass = Vision.number(c, Vision.BAR_GLASS) / 100f;
            alpha = Vision.number(c, Vision.BAR_ALPHA) / 100f;
            name = Vision.on(c, Vision.BAR_NAME);
            accent = Vision.accent(c);
        }

        boolean flat() {
            return "horizon".equals(style) || ("bas".equals(place) && !"anneau".equals(style));
        }
    }

    private static final int VIOLET = 0xFFB9A2FF;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final float d;
    private Look look;
    private float level, shown, speed, in, inTo;
    private boolean mute, animated = true, capped;
    private String out = "";
    private long at;
    private Runnable gone;

    BarView(Context c) {
        super(c);
        d = Vision.dp(c);
        look = new Look(c, Vision.get(c, Vision.BAR_STYLE));
        Typeface t = UiFonts.semibold(c);
        if (t != null) text.setTypeface(t);
        text.setFontFeatureSettings("tnum");
        text.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void look(Look l) {
        look = l;
        requestLayout();
        invalidate();
    }

    /** The level from 0 to 1. {@code first} puts the bar there at once instead of gliding to it. */
    void level(float to, boolean muted, String speaker, boolean cap, boolean first) {
        level = to;
        mute = muted;
        out = speaker == null ? "" : speaker;
        capped = cap;
        if (first || !animated) {
            shown = target();
            speed = 0;
        }
        wake();
    }

    void animated(boolean on) {
        animated = on;
    }

    void enter() {
        inTo = 1;
        gone = null;
        if (!animated) in = 1;
        wake();
    }

    void leave(Runnable then) {
        inTo = 0;
        gone = then;
        if (!animated) in = 0;
        wake();
    }

    private float target() {
        return mute ? 0 : level;
    }

    private void wake() {
        at = 0;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        float k = d * look.size;
        boolean flat = look.flat(), ring = "anneau".equals(look.style);
        setMeasuredDimension(Math.round((ring ? 168 : flat ? 460 : 176) * k), Math.round((ring ? 190 : flat ? 116 : 344) * k));
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = at == 0 ? 0.016f : Math.min(0.032f, (now - at) / 1000f);
        at = now;
        boolean more = false;
        // The level: a spring a little short of critical, so it lands softly.
        float to = target();
        if (animated && (Math.abs(to - shown) > 0.0008f || Math.abs(speed) > 0.004f)) {
            speed += (320 * (to - shown) - 30 * speed) * dt;
            shown += speed * dt;
            more = true;
        } else {
            shown = to;
            speed = 0;
        }
        // In within 260 ms, out within 180.
        if (in != inTo) {
            in = inTo > in ? Math.min(1, in + dt / 0.26f) : Math.max(0, in - dt / 0.18f);
            more = true;
        }
        if (in > 0) paint(c);
        if (more) postInvalidateOnAnimation();
        else if (in == 0 && gone != null) {
            Runnable g = gone;
            gone = null;
            post(g);
        }
    }

    private void paint(Canvas c) {
        float e = 1 - (1 - in) * (1 - in) * (1 - in);
        int save = c.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * e));
        if ("zoom".equals(look.move)) {
            float s = 0.82f + 0.18f * e;
            c.scale(s, s, getWidth() / 2f, getHeight() / 2f);
        } else if ("glisser".equals(look.move)) {
            float off = 34 * d * (1 - e);
            if ("bas".equals(look.place)) c.translate(0, off);
            else c.translate(look.place.contains("gauche") ? -off : off, 0);
        }
        float k = d * look.size, w = getWidth(), h = getHeight();
        switch (look.style) {
            case "anneau":
                ring(c, k, w, h);
                break;
            case "horizon":
                horizon(c, k, w, h);
                break;
            case "goutte":
                if (look.flat()) capsuleFlat(c, k, w, h, 2);
                else drop(c, k, w, h);
                break;
            case "trait":
                if (look.flat()) horizon(c, k, w, h);
                else line(c, k, w, h);
                break;
            case "lentille":
                if (look.flat()) capsuleFlat(c, k, w, h, 1);
                else lens(c, k, w, h);
                break;
            default:
                if (look.flat()) capsuleFlat(c, k, w, h, 0);
                else smoke(c, k, w, h);
        }
        c.restoreToCount(save);
    }

    // ---- shared strokes ----

    private void body(Canvas c, RectF b, float radius) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Math.round(255 * look.alpha) << 24 | 0x0B0D10);
        c.drawRoundRect(b, radius, radius, p);
        // Light catches the top of the glass, and its rim.
        p.setShader(solid(new LinearGradient(b.left, b.top, b.right, b.bottom, new int[]{alpha(0xFFFFFF, 0.16f * look.glass), 0x00FFFFFF, alpha(0xFFFFFF, 0.05f * look.glass)},
                new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP)));
        c.drawRoundRect(b, radius, radius, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setShader(solid(new LinearGradient(b.left, b.top, b.right, b.bottom, new int[]{alpha(Vision.COLD, 0.7f * look.glass), alpha(0xFFFFFF, 0.14f), alpha(Vision.WARM, 0.7f * look.glass)},
                null, Shader.TileMode.CLAMP)));
        c.drawRoundRect(b, radius, radius, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
    }

    /** A gradient is drawn through the paint's own transparency: back to opaque first. */
    private Shader solid(Shader x) {
        p.setAlpha(255);
        return x;
    }

    private static int alpha(int rgb, float a) {
        return Math.round(255 * Math.max(0, Math.min(1, a))) << 24 | (rgb & 0xFFFFFF);
    }

    private String number() {
        return mute ? "Muet" : String.valueOf(Math.round(level * 100));
    }

    private void number(Canvas c, float x, float y, float size) {
        text.setTextSize(Math.max(12 * d, mute ? size * 0.72f : size));
        text.setColor(Vision.IVORY);
        text.setShadowLayer(3.5f * d, 0, 0, 0xFF000000);
        c.drawText(number(), x, y, text);
        c.drawText(number(), x, y, text);
    }

    private void name(Canvas c, float x, float y, float room) {
        String s = capped ? "Plafond de nuit" : look.name ? out : "";
        if (s.isEmpty()) return;
        text.setTextSize(12.5f * d);
        text.setColor(Vision.IVORY);
        text.setShadowLayer(5 * d, 0, 0, 0xE6000000);
        while (s.length() > 4 && text.measureText(s) > room) s = s.substring(0, s.length() - 2).trim() + "…";
        c.drawText(s, x, y, text);
    }

    // ---- the styles ----

    /** Smoked glass filling with ivory: the plainest. */
    private void smoke(Canvas c, float k, float w, float h) {
        r.set(w / 2 - 28 * k, 20 * k, w / 2 + 28 * k, 268 * k);
        body(c, r, 22 * k);
        float top = r.top + 10 * k, bottom = r.bottom - 44 * k, y = bottom - (bottom - top) * shown;
        p.setColor(0x26F6F4EF);
        c.drawRoundRect(w / 2 - 7 * k, top, w / 2 + 7 * k, bottom, 7 * k, 7 * k, p);
        p.setColor(Vision.IVORY);
        if (shown > 0.004f) c.drawRoundRect(w / 2 - 7 * k, Math.min(y, bottom - 14 * k), w / 2 + 7 * k, bottom, 7 * k, 7 * k, p);
        number(c, w / 2, r.bottom - 16 * k, 19 * k);
        name(c, w / 2, r.bottom + 26 * k, w - 8 * d);
    }

    /** A lens travelling along a thread of light, splitting what passes through it. */
    private void lens(Canvas c, float k, float w, float h) {
        r.set(w / 2 - 33 * k, 20 * k, w / 2 + 33 * k, 272 * k);
        body(c, r, 33 * k);
        float top = r.top + 34 * k, bottom = r.bottom - 34 * k, y = bottom - (bottom - top) * shown;
        p.setColor(0x33F6F4EF);
        c.drawRoundRect(w / 2 - 1.5f * k, r.top + 16 * k, w / 2 + 1.5f * k, r.bottom - 16 * k, 2 * k, 2 * k, p);
        if (y < r.bottom - 17 * k) {
            float[] off = {-5, 0, 5};
            int[] col = {Vision.COLD_DEEP, Vision.IVORY, Vision.WARM_DEEP};
            for (int i = 0; i < 3; i++) {
                float x = w / 2 + off[i] * k * look.glass;
                p.setShader(solid(new LinearGradient(0, y, 0, r.bottom - 16 * k, col[i], alpha(col[i], 0.25f), Shader.TileMode.CLAMP)));
                c.drawRoundRect(x - 1.9f * k, y, x + 1.9f * k, r.bottom - 16 * k, 2 * k, 2 * k, p);
            }
            p.setShader(null);
        }
        float R = 26 * k;
        p.setShader(solid(new RadialGradient(w / 2 - R * 0.35f, y - R * 0.45f, R * 1.7f, new int[]{0xFF39424D, 0xFF14181D, 0xFF0B0D10}, null, Shader.TileMode.CLAMP)));
        c.drawCircle(w / 2, y, R, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * k);
        p.setShader(solid(new LinearGradient(w / 2 - R, y - R, w / 2 + R, y + R, new int[]{Vision.COLD, Vision.IVORY, Vision.WARM}, null, Shader.TileMode.CLAMP)));
        c.drawCircle(w / 2, y, R, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        number(c, w / 2, y + 6.5f * k, 19 * k);
        name(c, w / 2, r.bottom + 26 * k, w - 8 * d);
    }

    /** A glass filling with light, its surface curved while it moves. */
    private void drop(Canvas c, float k, float w, float h) {
        r.set(w / 2 - 31 * k, 20 * k, w / 2 + 31 * k, 272 * k);
        body(c, r, 31 * k);
        float in = 5 * k, l = r.left + in, rr = r.right - in, top = r.top + in, bottom = r.bottom - in, y = bottom - (bottom - top) * shown;
        path.reset();
        path.addRoundRect(l, top, rr, bottom, 26 * k, 26 * k, Path.Direction.CW);
        int s = c.save();
        c.clipPath(path);
        float bend = Math.max(-14, Math.min(14, speed * 16)) * k;
        path.reset();
        path.moveTo(l, bottom);
        path.lineTo(l, y + bend * 0.4f);
        path.cubicTo(l + 14 * k, y - bend, rr - 14 * k, y - bend, rr, y + bend * 0.4f);
        path.lineTo(rr, bottom);
        path.close();
        p.setShader(solid(new LinearGradient(l, y, rr, bottom, new int[]{Vision.COLD, Vision.COLD_DEEP, VIOLET, Vision.WARM}, null, Shader.TileMode.CLAMP)));
        if (shown > 0.004f) c.drawPath(path, p);
        p.setShader(solid(new LinearGradient(l, 0, rr, 0, new int[]{alpha(0xFFFFFF, 0.42f * look.glass), 0x00FFFFFF, 0x33000000}, new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP)));
        c.drawRect(l, y, rr, bottom, p);
        p.setShader(null);
        c.restoreToCount(s);
        number(c, w / 2, r.bottom - 22 * k, 20 * k);
        name(c, w / 2, r.bottom + 26 * k, w - 8 * d);
    }

    /** A number and a thread of light beside it. */
    private void line(Canvas c, float k, float w, float h) {
        float x = w / 2, top = 30 * k, bottom = 236 * k, y = bottom - (bottom - top) * shown;
        p.setColor(0x80000000);
        c.drawRoundRect(x - 4.5f * k, top - 2 * k, x + 4.5f * k, bottom + 2 * k, 5 * k, 5 * k, p);
        p.setColor(0x4DF6F4EF);
        c.drawRoundRect(x - 2 * k, top, x + 2 * k, bottom, 2 * k, 2 * k, p);
        p.setColor(look.accent);
        if (shown > 0.004f) c.drawRoundRect(x - 2.6f * k, y, x + 2.6f * k, bottom, 3 * k, 3 * k, p);
        number(c, x, bottom + 32 * k, 22 * k);
        name(c, x, bottom + 56 * k, w - 8 * d);
    }

    /** A line of horizon with the sun where the level is. */
    private void horizon(Canvas c, float k, float w, float h) {
        float l = 34 * k, rr = w - 78 * k, y = 40 * k, x = l + (rr - l) * shown;
        r.set(8 * k, 12 * k, w - 8 * k, 68 * k);
        body(c, r, 28 * k);
        p.setColor(0x33F6F4EF);
        c.drawRoundRect(l, y - 1.5f * k, rr, y + 1.5f * k, 2 * k, 2 * k, p);
        p.setShader(solid(new LinearGradient(l, 0, Math.max(l + 1, x), 0, new int[]{alpha(Vision.COLD_DEEP, 0.4f), Vision.COLD, Vision.WARM}, null, Shader.TileMode.CLAMP)));
        if (shown > 0.004f) c.drawRoundRect(l, y - 2 * k, x, y + 2 * k, 2 * k, 2 * k, p);
        float glow = 22 * k;
        p.setShader(solid(new RadialGradient(x, y, glow, new int[]{alpha(Vision.WARM, 0.75f * look.glass), 0x00FF9A6B}, null, Shader.TileMode.CLAMP)));
        c.drawCircle(x, y, glow, p);
        p.setShader(null);
        p.setColor(Vision.IVORY);
        c.drawCircle(x, y, 5 * k, p);
        number(c, w - 42 * k, y + 7 * k, 20 * k);
        name(c, w / 2, r.bottom + 24 * k, w - 20 * d);
    }

    /** Lentille, Goutte and Fumé laid flat, for the bottom of the screen. */
    private void capsuleFlat(Canvas c, float k, float w, float h, int kind) {
        r.set(8 * k, 12 * k, w - 8 * k, 68 * k);
        body(c, r, 28 * k);
        float l = 34 * k, rr = w - 84 * k, y = 40 * k, half = (kind == 2 ? 11 : 6) * k, x = l + (rr - l) * shown;
        p.setColor(0x26F6F4EF);
        c.drawRoundRect(l, y - half, rr, y + half, half, half, p);
        if (kind == 0) p.setColor(Vision.IVORY);
        else p.setShader(solid(new LinearGradient(l, 0, rr, 0, new int[]{Vision.COLD_DEEP, Vision.COLD, kind == 1 ? Vision.IVORY : VIOLET, Vision.WARM}, null, Shader.TileMode.CLAMP)));
        if (shown > 0.004f) c.drawRoundRect(l, y - half, Math.max(x, l + 2 * half), y + half, half, half, p);
        p.setShader(null);
        if (kind == 1) {
            float R = 18 * k;
            p.setColor(0xF214181D);
            c.drawCircle(Math.max(x, l + half), y, R, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * k);
            p.setShader(solid(new LinearGradient(x - R, y - R, x + R, y + R, new int[]{Vision.COLD, Vision.IVORY, Vision.WARM}, null, Shader.TileMode.CLAMP)));
            c.drawCircle(Math.max(x, l + half), y, R, p);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
        }
        number(c, w - 45 * k, y + 7 * k, 20 * k);
        name(c, w / 2, r.bottom + 24 * k, w - 20 * d);
    }

    private void ring(Canvas c, float k, float w, float h) {
        float R = 58 * k, x = w / 2, y = 78 * k;
        r.set(x - R - 10 * k, y - R - 10 * k, x + R + 10 * k, y + R + 10 * k);
        body(c, r, R + 10 * k);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(8 * k);
        p.setColor(0x2EF6F4EF);
        r.set(x - R + 6 * k, y - R + 6 * k, x + R - 6 * k, y + R - 6 * k);
        c.drawArc(r, 135, 270, false, p);
        p.setShader(solid(new LinearGradient(x - R, y + R, x + R, y - R, new int[]{Vision.COLD_DEEP, Vision.COLD, Vision.IVORY, Vision.WARM}, null, Shader.TileMode.CLAMP)));
        if (shown > 0.004f) c.drawArc(r, 135, 270 * Math.min(1, shown), false, p);
        p.setShader(null);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
        number(c, x, y + 11 * k, 32 * k);
        name(c, x, y + R + 32 * k, w - 8 * d);
    }
}
