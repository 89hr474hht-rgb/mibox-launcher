package com.gathin.tvhome.mibox;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.util.Random;

/**
 * A wallpaper of the light edition: the scene as the shader draws it, kept as a small picture, with the home's veil and
 * the chosen light already in it. The home then has one opaque layer at its back and nothing else: no thread, no
 * surface, no OpenGL.
 */
final class Still {
    /** The home's own veil, from top to bottom: it keeps the words readable. */
    static final int[] VEIL = {0x73000000, 0x1A000000, 0x40000000, 0xD9000000};

    private static Bitmap last;
    private static String lastFor = "";

    private Still() {
    }

    /** The wallpaper as set, or null for plain black. With veil, as it stands behind the home. */
    static Drawable of(Context c, boolean veil) {
        String scene = Vision.sceneNow(c);
        int id = picture(scene);
        if (id == 0) return null;
        float light = Vision.light(Vision.get(c, Vision.LIGHT));
        String key = scene + light + veil;
        Bitmap b;
        synchronized (Still.class) {
            if (!key.equals(lastFor)) {
                last = draw(c.getResources(), id, light, veil);
                lastFor = last == null ? "" : key;
            }
            b = last;
        }
        if (b == null) return null;
        BitmapDrawable d = new BitmapDrawable(c.getResources(), b);
        d.setFilterBitmap(true);
        return d;
    }

    static int picture(String scene) {
        switch (scene) {
            case "prisme":
                return R.drawable.mibox_still_prisme;
            case "aurore":
                return R.drawable.mibox_still_aurore;
            case "dunes":
                return R.drawable.mibox_still_dunes;
            default:
                return 0;
        }
    }

    private static Bitmap draw(Resources r, int id, float light, boolean veil) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            o.inMutable = true;
            Bitmap b = BitmapFactory.decodeResource(r, id, o);
            if (b == null) return null;
            Canvas c = new Canvas(b);
            if (light < 1) c.drawColor(Math.round(255 * (1 - light)) << 24);
            if (veil) {
                Paint p = new Paint(Paint.DITHER_FLAG);
                p.setShader(new LinearGradient(0, 0, 0, b.getHeight(), VEIL, null, Shader.TileMode.CLAMP));
                c.drawPaint(p);
            }
            grain(b);
            b.setHasAlpha(false);
            b.prepareToDraw();
            return b;
        } catch (RuntimeException | OutOfMemoryError e) {
            Logs.failed("Still.draw", e);
            return null;
        }
    }

    /** One step of noise, no more: slow gradients this dark would show their steps on a large screen. */
    private static void grain(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w];
        Random dice = new Random(7);
        for (int y = 0; y < h; y++) {
            b.getPixels(px, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) {
                int p = px[x];
                // Black stays black: an OLED panel turns it off.
                if ((p & 0xFEFEFE) != 0 && (dice.nextInt() & 1) == 0) {
                    int r = Math.min(255, (p >> 16 & 0xFF) + 1), g = Math.min(255, (p >> 8 & 0xFF) + 1), a = Math.min(255, (p & 0xFF) + 1);
                    px[x] = 0xFF000000 | r << 16 | g << 8 | a;
                }
            }
            b.setPixels(px, 0, w, 0, y, w, 1);
        }
    }
}
