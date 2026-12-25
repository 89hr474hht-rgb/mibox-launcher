package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * LaunchOS's volume bar, drawn in one view: a speaker whose waves follow the level, one ivory gauge, one figure. Four
 * styles share those parts. The level glides on a spring, and the bar gives a small push when there is nothing further
 * to turn. A frame is asked for only while something moves. Used over the apps by VolumeBar and as the settings page's
 * preview.
 */
@SuppressLint("ViewConstructor")
final class BarView extends View {
    /** How the bar is set, read once each time it comes up. */
    static final class Look {
        final String style, place, move;
        final float size, alpha;
        final boolean name;
        /** Standing exactly over Android's own volume bar, which nothing can switch off. */
        final boolean cover;

        Look(Context c, String style) {
            this.style = style;
            cover = Vision.on(c, Vision.BAR_COVER);
            place = cover ? "droite" : Vision.get(c, Vision.BAR_PLACE);
            move = Vision.get(c, Vision.BAR_MOVE);
            String s = Vision.get(c, Vision.BAR_SIZE);
            size = "petite".equals(s) ? 0.85f : "grande".equals(s) ? 1.22f : 1f;
            alpha = cover ? 1 : Vision.number(c, Vision.BAR_ALPHA) / 100f;
            name = Vision.on(c, Vision.BAR_NAME);
        }

        /** Colonne and Filet stand up at the sides of the screen, and lie down at its top and foot. */
        boolean upright() {
            return cover || ("colonne".equals(style) || "filet".equals(style)) && ("droite".equals(place) || "gauche".equals(place));
        }

        // Android 11's bar, in dp: 40 wide and 267 high, its middle 40 from the right edge and half-way down the
        // screen. Ours is a little larger at every size of its own.

        /** The standing capsule's width over Android's bar, before the size is applied. */
        static float coverWidth(String style, float size) {
            float w = "colonne".equals(style) ? 66 : "filet".equals(style) ? 50 : "chiffre".equals(style) ? 84 : 58;
            return Math.max(w, 48 / size);
        }

        static float coverHeight(float size) {
            return Math.max(276, 276 / size);
        }

        /** From the capsule's middle to the screen's edge, before the size is applied. */
        static float coverEdge(String style, float size) {
            return Math.max(40 / size, coverWidth(style, size) / 2 + 14 / size);
        }
    }

    /** Room around the bar for its shadow. */
    private static final float ROOM = 16, COVER_ROOM = 34;
    private static final int DOCK_MS = 450;
    private static final int PLATE = 0x101216, DARK = 0xFF101216;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF(), arc = new RectF();
    private final Path path = new Path(), speaker = new Path();
    private final Typeface semibold, medium;
    private final float d;
    private Look look;
    private float level, shown, speed, in, inTo, push, pushSpeed, muted;
    private boolean mute, animated = true, capped;
    private String out = "";
    private long at;
    /** From 0, standing clear, to 1, joined to the edge of the screen. */
    private float edge, edgeTo;
    private final Runnable undock = () -> {
        edgeTo = 0;
        wake();
    };
    private Runnable gone;

    BarView(Context c) {
        super(c);
        d = Vision.dp(c);
        look = new Look(c, Vision.get(c, Vision.BAR_STYLE));
        semibold = UiFonts.semibold(c);
        medium = UiFonts.medium(c);
        text.setFontFeatureSettings("tnum");
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        // The speaker, on a 24 grid.
        speaker.moveTo(3.4f, 9.4f);
        speaker.lineTo(6.6f, 9.4f);
        speaker.lineTo(10.8f, 5.9f);
        speaker.lineTo(10.8f, 18.1f);
        speaker.lineTo(6.6f, 14.6f);
        speaker.lineTo(3.4f, 14.6f);
        speaker.close();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void look(Look l) {
        look = l;
        requestLayout();
        invalidate();
    }

    /** The level from 0 to 1. {@code first} puts the bar there at once instead of gliding to it. */
    void level(float to, boolean silent, String name, boolean cap, boolean first) {
        level = to;
        mute = silent;
        out = name == null ? "" : name;
        capped = cap;
        if (first || !animated) {
            shown = target();
            speed = 0;
            muted = mute ? 1 : 0;
        }
        wake();
    }

    /** Nothing further to turn: the bar gives a little towards 1 (louder) or -1 (softer), and comes back. */
    void nudge(int way) {
        if (!animated) return;
        pushSpeed = way * 190;
        wake();
    }

    void animated(boolean on) {
        animated = on;
    }

    void enter() {
        inTo = 1;
        gone = null;
        if (!animated || look.cover) in = 1;   // at once: Android's bar is coming up under it
        wake();
    }

    /**
     * Over Android's bar, ours starts joined to the screen's edge, comes away from it, and joins it again before it
     * leaves: Android's slides in and out through that edge, and would be seen going by.
     */
    void dock() {
        edge = edgeTo = 1;
        removeCallbacks(undock);
        postDelayed(undock, DOCK_MS);
        wake();
    }

    /** Drawn whole and at the edge while its window is out of sight: that picture is the first one seen next time. */
    void rest() {
        in = inTo = edge = edgeTo = 1;
        gone = null;
        removeCallbacks(undock);
        wake();
    }

    void dockAgain() {
        removeCallbacks(undock);
        edgeTo = 1;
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
    protected void onMeasure(int ws, int hs) {
        float w, h;
        boolean up = look.upright();
        if (look.cover) {
            w = Look.coverEdge(look.style, look.size) + 90;
            h = Look.coverHeight(look.size) + 2 * COVER_ROOM;
        } else switch (look.style) {
            case "colonne":
                w = up ? 150 : 316;
                h = up ? 262 : 92;
                break;
            case "filet":
                w = up ? 150 : 380;
                h = up ? 292 : 84;
                break;
            case "chiffre":
                w = 208;
                h = 166;
                break;
            default:
                w = 356;
                h = 96;
        }
        setMeasuredDimension(Math.round(w * d * look.size), Math.round(h * d * look.size));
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
            speed += (340 * (to - shown) - 32 * speed) * dt;
            shown += speed * dt;
            more = true;
        } else {
            shown = to;
            speed = 0;
        }
        if (Math.abs(push) > 0.05f || Math.abs(pushSpeed) > 2) {
            pushSpeed += (-620 * push - 30 * pushSpeed) * dt;
            push += pushSpeed * dt;
            more = true;
        } else {
            push = pushSpeed = 0;
        }
        float silent = mute ? 1 : 0;
        if (muted != silent) {
            muted = !animated ? silent : silent > muted ? Math.min(1, muted + dt / 0.16f) : Math.max(0, muted - dt / 0.16f);
            more = true;
        }
        if (edge != edgeTo) {
            edge = !animated ? edgeTo : edgeTo > edge ? Math.min(1, edge + dt / 0.16f) : Math.max(0, edge - dt / 0.26f);
            more = true;
        }
        // In within 280 ms, out within 180.
        if (in != inTo) {
            in = inTo > in ? Math.min(1, in + dt / 0.28f) : Math.max(0, in - dt / 0.18f);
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
        int save = in < 1 ? c.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * e)) : c.save();
        if ("zoom".equals(look.move)) {
            float s = 0.86f + 0.14f * e;
            c.scale(s, s, getWidth() / 2f, getHeight() / 2f);
        } else if ("glisser".equals(look.move)) {
            float off = 22 * d * (1 - e);
            if (look.place.startsWith("haut")) c.translate(0, -off);
            else if ("bas".equals(look.place)) c.translate(0, off);
            else c.translate("gauche".equals(look.place) ? -off : off, 0);
        }
        boolean up = look.upright() || "chiffre".equals(look.style);
        c.translate(up ? 0 : push * d, up ? -push * d : 0);
        c.scale(d * look.size, d * look.size);   // from here on, every measure is in dp
        float w = getWidth() / (d * look.size), h = getHeight() / (d * look.size);
        if (look.cover) cover(c, w, h);
        else switch (look.style) {
            case "colonne":
                if (up) column(c, w);
                else row(c, w, h);
                break;
            case "filet":
                if (up) thread(c, w);
                else threadFlat(c, w, h);
                break;
            case "chiffre":
                figure(c, w, h);
                break;
            default:
                plain(c, w, h);
        }
        c.restoreToCount(save);
    }

    // ---- shared parts, in dp ----

    /** The dark plate under a bar: even, opaque enough for any picture, with a hairline and a soft shadow. */
    private void plate(Canvas c, float radius, float strength) {
        float a = look.alpha * strength;
        p.setColor(Math.round(255 * a) << 24 | PLATE);
        p.setShadowLayer(12, 0, 4, 0x59000000);
        c.drawRoundRect(r, radius, radius, p);
        p.clearShadowLayer();
        line.setStrokeWidth(0.8f);
        line.setColor(Math.round(38 * strength) << 24 | 0xFFFFFF);
        arc.set(r.left + 0.4f, r.top + 0.4f, r.right - 0.4f, r.bottom - 0.4f);
        c.drawRoundRect(arc, radius - 0.4f, radius - 0.4f, line);
    }

    private static float step(float v, float from) {
        return Math.max(0, Math.min(1, (v - from) / 0.1f));
    }

    private static int fade(int color, float a) {
        return Math.round((color >>> 24) * a) << 24 | color & 0xFFFFFF;
    }

    /** The speaker centred on a point; its waves come one by one with the level, a cross takes their place when muted. */
    private void icon(Canvas c, float x, float y, float size, int color) {
        c.save();
        c.translate(x - size / 2, y - size / 2);
        c.scale(size / 24, size / 24);
        p.setColor(color);
        c.drawPath(speaker, p);
        line.setStrokeWidth(1.5f);
        line.setColor(color);
        c.drawPath(speaker, line);
        line.setStrokeWidth(1.9f);
        float sound = 1 - muted;
        float[] from = {0.005f, 0.34f, 0.67f};
        for (int i = 0; i < 3; i++) {
            float radius = 3.7f + 3.1f * i, a = step(shown, from[i]);
            line.setColor(fade(color, sound * (0.22f + 0.78f * a)));
            arc.set(11.6f - radius, 12 - radius, 11.6f + radius, 12 + radius);
            c.drawArc(arc, -42, 84, false, line);
        }
        if (muted > 0) {
            line.setColor(fade(color, muted));
            float half = 2.5f * muted;
            c.drawLine(17.2f - half, 12 - half, 17.2f + half, 12 + half, line);
            c.drawLine(17.2f - half, 12 + half, 17.2f + half, 12 - half, line);
        }
        c.restore();
    }

    /** The figure follows the gauge, so both land together. */
    private String number() {
        return mute ? "Muet" : String.valueOf(Math.max(0, Math.min(100, Math.round(shown * 100))));
    }

    private void write(Canvas c, String s, float x, float y, float size, int color, Paint.Align align, Typeface face) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(align);
        c.drawText(s, x, y, text);
    }

    /** What the bar is for: the speaker, or why it stops there. */
    private String label(float room, float size) {
        String s = capped ? "Plafond de nuit" : look.name ? out : "";
        text.setTypeface(medium);
        text.setTextSize(size);
        if (s.isEmpty() || text.measureText(s) <= room) return s;
        int n = text.breakText(s, true, room - text.measureText("…"), null);
        return s.substring(0, Math.max(1, n)).trim() + "…";
    }

    /** A gauge from (x1, y) to (x2, y). */
    private void gauge(Canvas c, float x1, float x2, float y, float thick) {
        float h = thick / 2, x = x1 + (x2 - x1) * Math.max(0, Math.min(1, shown));
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(x1, y - h, x2, y + h, h, h, p);
        p.setColor(capped ? Vision.WARM : Vision.IVORY);
        if (shown > 0.004f) c.drawRoundRect(x1, y - h, Math.max(x, x1 + thick), y + h, h, h, p);
    }

    // ---- the styles ----

    /** Épure: speaker, gauge, figure on one dark capsule; the speaker's name above the gauge when there is one. */
    private void plain(Canvas c, float w, float h) {
        r.set(ROOM, ROOM, w - ROOM, h - ROOM);
        plate(c, r.height() / 2, 1);
        float y = r.centerY(), left = r.left + 60, right = r.right - 66;
        icon(c, r.left + 33, y, 26, Vision.IVORY);
        String s = label(right - left, 13);
        if (!s.isEmpty()) write(c, s, left, y - 5.5f, 13, capped ? Vision.WARM : 0xCCF6F4EF, Paint.Align.LEFT, medium);
        gauge(c, left, right, s.isEmpty() ? y : y + 9.5f, 5);
        write(c, number(), r.right - 24, y + (mute ? 5.4f : 7.6f), mute ? 15 : 21, Vision.IVORY, Paint.Align.RIGHT, semibold);
    }

    /** Colonne: the capsule is the gauge, filling with ivory; what the light reaches turns dark. */
    private void column(Canvas c, float w) {
        r.set(w / 2 - 33, ROOM, w / 2 + 33, ROOM + 200);
        fill(c, w / 2);
        under(c, w / 2, r.bottom + 23, w - 12);
    }

    private void fill(Canvas c, float x) {
        plate(c, 26, 1);
        float y = r.bottom - r.height() * Math.max(0, Math.min(1, shown));
        inside(c, x, Vision.IVORY);
        path.reset();
        path.addRoundRect(r, 26, 26, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        c.clipRect(r.left, y, r.right, r.bottom);
        p.setColor(capped ? Vision.WARM : Vision.IVORY);
        c.drawRect(r, p);
        inside(c, x, DARK);
        c.restore();
    }

    /** Every style standing over Android's bar: the figure on top, the gauge, the speaker at the foot. */
    private void cover(Canvas c, float w, float h) {
        float x = w - Look.coverEdge(look.style, look.size), half = Look.coverWidth(look.style, look.size) / 2, tall = Look.coverHeight(look.size) / 2;
        r.set(x - half, h / 2 - tall, x + half, h / 2 + tall);
        r.right += (w + 30 - r.right) * edge * edge * (3 - 2 * edge);
        if ("colonne".equals(look.style)) {
            fill(c, x);
        } else {
            boolean thin = "filet".equals(look.style), big = "chiffre".equals(look.style);
            plate(c, Math.min(half, 29), 1);
            float size = big ? 38 : thin ? 16 : 21, wide = thin ? 1.5f : 2.75f, top = r.top + (big ? 74 : 56), bottom = r.bottom - 58;
            float y = bottom - (bottom - top) * Math.max(0, Math.min(1, shown));
            write(c, number(), x, r.top + (big ? 50 : 38), mute ? big ? 22 : 14 : size, Vision.IVORY, Paint.Align.CENTER, semibold);
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(x - wide, top, x + wide, bottom, wide, wide, p);
            p.setColor(capped ? Vision.WARM : Vision.IVORY);
            if (shown > 0.004f) c.drawRoundRect(x - wide, Math.min(y, bottom - 2 * wide), x + wide, bottom, wide, wide, p);
            icon(c, x + 1, r.bottom - 31, thin ? 21 : 25, Vision.IVORY);
        }
        String s = label(w - 24, 13);
        under(c, Math.min(x, w - 12 - text.measureText(s) / 2), r.bottom + 23, w - 24);
    }

    private void inside(Canvas c, float x, int color) {
        write(c, number(), x, r.top + 34, mute ? 15 : 21, color, Paint.Align.CENTER, semibold);
        icon(c, x + 1, r.bottom - 32, 27, color);
    }

    /** Colonne lying down. */
    private void row(Canvas c, float w, float h) {
        r.set(ROOM, ROOM, w - ROOM, h - ROOM);
        plate(c, 24, 1);
        float x = r.left + r.width() * Math.max(0, Math.min(1, shown)), y = r.centerY();
        String s = label(r.width() - 140, 14);
        for (int i = 0; i < 2; i++) {
            int color = i == 0 ? Vision.IVORY : DARK;
            c.save();
            if (i == 1) {
                path.reset();
                path.addRoundRect(r, 24, 24, Path.Direction.CW);
                c.clipPath(path);
                c.clipRect(r.left, r.top, x, r.bottom);
                p.setColor(capped ? Vision.WARM : Vision.IVORY);
                c.drawRect(r, p);
            }
            icon(c, r.left + 32, y, 26, color);
            if (!s.isEmpty()) write(c, s, r.left + 58, y + 5, 14, color, Paint.Align.LEFT, medium);
            write(c, number(), r.right - 24, y + (mute ? 5.4f : 7.6f), mute ? 15 : 21, color, Paint.Align.RIGHT, semibold);
            c.restore();
        }
    }

    /** Filet: a thread of light on the faintest plate, for a film. */
    private void thread(Canvas c, float w) {
        r.set(w / 2 - 25, ROOM, w / 2 + 25, ROOM + 230);
        plate(c, 25, 0.8f);
        float top = r.top + 24, bottom = r.bottom - 74, y = bottom - (bottom - top) * Math.max(0, Math.min(1, shown));
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(w / 2 - 1.5f, top, w / 2 + 1.5f, bottom, 1.5f, 1.5f, p);
        p.setColor(capped ? Vision.WARM : Vision.IVORY);
        if (shown > 0.004f) c.drawRoundRect(w / 2 - 1.5f, y, w / 2 + 1.5f, bottom, 1.5f, 1.5f, p);
        write(c, number(), w / 2, bottom + 27, mute ? 13 : 16, Vision.IVORY, Paint.Align.CENTER, semibold);
        icon(c, w / 2 + 1, r.bottom - 24, 21, Vision.IVORY);
        under(c, w / 2, r.bottom + 23, w - 12);
    }

    private void threadFlat(Canvas c, float w, float h) {
        r.set(ROOM, ROOM, w - ROOM, ROOM + 42);
        plate(c, 21, 0.8f);
        float y = r.centerY();
        icon(c, r.left + 26, y, 21, Vision.IVORY);
        gauge(c, r.left + 48, r.right - 58, y, 3);
        write(c, number(), r.right - 20, y + (mute ? 4.6f : 5.8f), mute ? 13 : 16, Vision.IVORY, Paint.Align.RIGHT, semibold);
        if (capped) under(c, w / 2, r.bottom + 20, w - 12);
    }

    /** Chiffre: the figure first, large, and its gauge under it. */
    private void figure(Canvas c, float w, float h) {
        r.set(ROOM, ROOM, w - ROOM, h - ROOM);
        plate(c, 28, 1);
        String s = label(r.width() - 36, 13);
        float x = r.centerX(), lift = s.isEmpty() ? 6 : 0;
        write(c, number(), x, r.top + 69 + lift, mute ? 40 : 62, Vision.IVORY, Paint.Align.CENTER, semibold);
        gauge(c, r.left + 26, r.right - 26, r.top + 90 + lift, 4);
        if (!s.isEmpty()) write(c, s, x, r.bottom - 17, 13, capped ? Vision.WARM : 0xCCF6F4EF, Paint.Align.CENTER, medium);
    }

    /** The speaker's name under a standing bar, over the picture: its own shadow keeps it readable. */
    private void under(Canvas c, float x, float y, float room) {
        String s = label(room, 13);
        if (s.isEmpty()) return;
        text.setShadowLayer(5, 0, 0, 0xE6000000);
        write(c, s, x, y, 13, Vision.IVORY, Paint.Align.CENTER, medium);
        write(c, s, x, y, 13, Vision.IVORY, Paint.Align.CENTER, medium);
        text.clearShadowLayer();
    }
}
