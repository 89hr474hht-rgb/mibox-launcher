package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * LaunchOS's opening: a line of light crosses the black, a lens forms on its way and splits it into cold and warm,
 * then the three colours meet again on the other side as the name comes in. 2.8 seconds, drawn, no video.
 */
final class OpeningView extends View {
    static final long LENGTH_MS = 2800;
    private static final float ANGLE = -35f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path lens = new Path();
    private float t;

    OpeningView(Context c) {
        super(c);
    }

    /** Where the opening is, from 0 to 1. */
    void at(float x) {
        t = x;
        invalidate();
    }

    private static float step(float t, float from, float to) {
        float x = Math.max(0, Math.min(1, (t - from) / (to - from)));
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), R = h * 0.15f, cx = w / 2, cy = h * 0.40f;
        c.drawColor(0xFF000000);
        float line = step(t, 0f, 0.34f), round = step(t, 0.20f, 0.46f), split = step(t, 0.36f, 0.72f), rest = step(t, 0.70f, 1f);
        float far = w * 0.62f, x = -far + 2 * far * line, half = h * 0.0125f;

        int s = c.save();
        c.rotate(ANGLE, cx, cy);
        // The light outside the lens; it draws back to the mark's own width at the end.
        float reach = far + (R * 1.45f - far) * rest;
        p.setShader(new LinearGradient(cx - reach, 0, cx + reach, 0, new int[]{0x00F6F4EF, 0xFFF6F4EF, 0xFFF6F4EF, 0x00F6F4EF},
                new float[]{0, 0.35f - 0.3f * rest, 0.65f + 0.3f * rest, 1}, Shader.TileMode.CLAMP));
        c.drawRect(Math.max(cx - far, cx - reach), cy - half, Math.min(cx + x, cx + reach), cy + half, p);
        p.setShader(null);
        c.restoreToCount(s);
        if (round <= 0) return;

        // The glass.
        float r = R * (0.72f + 0.28f * round);
        p.setAlpha(255);
        p.setColor(0xFF000000);
        c.drawCircle(cx, cy, r * 1.08f, p);
        p.setShader(new RadialGradient(cx - r * 0.4f, cy - r * 0.5f, r * 1.7f, 0xFF2A3038, 0xFF0B0D10, Shader.TileMode.CLAMP));
        p.setAlpha(Math.round(255 * round));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);

        lens.reset();
        lens.addCircle(cx, cy, r, Path.Direction.CW);
        s = c.save();
        c.clipPath(lens);
        c.rotate(ANGLE, cx, cy);
        int layer = c.saveLayerAlpha(cx - r * 1.5f, cy - r * 1.5f, cx + r * 1.5f, cy + r * 1.5f, Math.round(255 * round));
        band(c, cx, cy, r, (0.03f + 0.17f * split) * r, 0.20f * r, 0xFFFF6A32);
        band(c, cx, cy, r, 0.12f * split * r, 0.18f * r, 0x9E3FE08A);
        band(c, cx, cy, r, 0.32f * split * r, 0.20f * r, 0xFF2E9BFF);
        band(c, cx, cy, r, 0.21f * split * r, 0.14f * r, 0xFFFFFDF8);
        c.restoreToCount(layer);
        c.restoreToCount(s);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.06f);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, new int[]{0xF2FFFFFF, 0x47FFFFFF, 0xB3FFFFFF}, null, Shader.TileMode.CLAMP));
        p.setAlpha(Math.round(255 * round));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
    }

    /** One colour inside the lens, added to the others as light is. */
    private void band(Canvas c, float cx, float cy, float r, float down, float thick, int color) {
        p.setColor(color);
        if (android.os.Build.VERSION.SDK_INT >= 29) p.setBlendMode(BlendMode.SCREEN);
        else p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        c.drawRect(cx - r * 1.5f, cy + down - thick / 2, cx + r * 1.5f, cy + down + thick / 2, p);
        p.setXfermode(null);
    }
}
