package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * LaunchOS's opening: on black, a point of light opens into a line, the name rises out of it letter by letter, and the
 * line closes again. 2.6 seconds, drawn, no video. The same view plays in the settings, at any size.
 */
final class OpeningView extends View {
    static final long LENGTH_MS = 2600;
    /** When the name starts to rise, which the sound's one note goes with. */
    static final long NAME_MS = 680;
    private static final String NAME = "LaunchOS";
    private static final Interpolator OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f), BOTH = new PathInterpolator(0.65f, 0f, 0.35f, 1f);

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint();
    private final float[] x = new float[NAME.length() + 1];
    private float t, away;
    private float glowFor = -1;

    OpeningView(Context c) {
        super(c);
        Typeface face = UiFonts.semibold(c);
        text.setTypeface(face != null ? face : Typeface.DEFAULT_BOLD);
        text.setColor(Vision.IVORY);
        text.setLetterSpacing(-0.045f);
    }

    /** Where the opening is, from 0 to 1. */
    void at(float to) {
        t = to;
        invalidate();
    }

    /** From 0 to 1: the name draws nearer and goes, as the home comes up behind. */
    void leave(float share) {
        away = share;
        invalidate();
    }

    private static float span(float ms, float from, float to) {
        return Math.max(0, Math.min(1, (ms - from) / (to - from)));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), ms = t * LENGTH_MS, cx = w / 2, cy = h * 0.5f, u = h / 540f;
        if (w == 0) return;
        float gone = BOTH.getInterpolation(away);
        c.drawColor(Math.round(255 * (1 - gone)) << 24);
        float born = OUT.getInterpolation(span(ms, 0, 380)), open = OUT.getInterpolation(span(ms, 300, 1150)),
                close = BOTH.getInterpolation(span(ms, 1300, 2050)), shine = span(ms, 500, 1300) * (1 - 0.55f * span(ms, 1500, 2500));

        // A breath of light behind the name.
        if (glowFor != w) {
            glowFor = w;
            glow.setShader(new RadialGradient(0, 0, 330 * u, new int[]{0x3D8FB4E6, 0x145C7FB8, 0x00000000}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
        }
        int s = c.save();
        c.translate(cx, cy);
        c.scale(1.35f, 0.62f);
        glow.setAlpha(Math.round(255 * shine * (1 - gone)));
        c.drawRect(-330 * u, -330 * u, 330 * u, 330 * u, glow);
        c.restoreToCount(s);

        text.setTextSize(74 * u);
        x[0] = 0;
        for (int i = 0; i < NAME.length(); i++) x[i + 1] = text.measureText(NAME, 0, i + 1);
        float wide = x[NAME.length()], left = cx - wide / 2, base = cy + 24 * u, line = base + 24 * u;

        s = c.save();
        float near = 1 + 0.06f * gone;
        c.scale(near, near, cx, cy);
        // The letters rise from under the line, from the middle out.
        int clip = c.save();
        c.clipRect(0, 0, w, line);
        for (int i = 0; i < NAME.length(); i++) {
            float late = Math.abs(i - (NAME.length() - 1) / 2f) * 46;
            float up = OUT.getInterpolation(span(ms, NAME_MS + late, NAME_MS + late + 900));
            if (up <= 0) continue;
            text.setAlpha(Math.round(255 * Math.min(1, up * 1.4f) * (1 - gone)));
            c.drawText(NAME, i, i + 1, left + x[i], base + (1 - up) * 92 * u, text);
        }
        c.restoreToCount(clip);

        // The point, the line, and the line closing on itself.
        float half = (2.6f * u + (wide / 2 + 6 * u) * open) * (1 - close), thick = (2.6f - 1.7f * open) * u * born;
        float a = born * (1 - span(ms, 1850, 2080)) * (1 - gone);
        if (a > 0 && thick > 0) {
            float y = cy + (line - cy) * open;
            p.setColor(Vision.IVORY);
            p.setAlpha(Math.round(255 * a));
            c.drawRoundRect(cx - half - thick, y - thick, cx + half + thick, y + thick, thick, thick, p);
        }
        c.restoreToCount(s);
    }
}
