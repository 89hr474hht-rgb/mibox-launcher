package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;

/**
 * What stands for the music on screen. A collection without a picture gets one drawn from its name: its own hue, always
 * the same, a ring of light and its initials. Favourites are rose. The light behind a page is its picture, blurred once.
 */
final class MusicArt {
    private MusicArt() {
    }

    static float hue(String key, String name) {
        if (MusicLibrary.FAVORITES.equals(key)) return 345f;
        String s = name == null ? "" : name;
        int h = 0;
        for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i);
        return (h & 0x7fffffff) % 360;
    }

    static int color(float hue, float sat, float value, int alpha) {
        return Color.HSVToColor(alpha, new float[]{hue, sat, value});
    }

    /** A rounded square in a muted, dark tone of the hue: it tells collections apart without pulling the eye. */
    static GradientDrawable cover(float hue, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color(hue, 0.42f, 0.40f, 255));
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** The initials of the first two words that start with a letter or a figure. */
    static String initials(String name) {
        StringBuilder out = new StringBuilder();
        for (String w : name.trim().split("[\\s\\-_.,()]+")) {
            if (w.isEmpty() || !Character.isLetterOrDigit(w.codePointAt(0))) continue;
            out.appendCodePoint(Character.toUpperCase(w.codePointAt(0)));
            if (out.codePointCount(0, out.length()) == 2) break;
        }
        return out.toString();
    }

    /** The drawn picture. {@code icon}: in place of the initials, or 0. */
    static Bitmap draw(Context c, String key, String name, int icon, int side) {
        float h = hue(key, name);
        Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, 0, side * 0.7f, side, color(h, 0.56f, 0.46f, 255), color((h + 38) % 360, 0.72f, 0.13f, 255), Shader.TileMode.CLAMP));
        g.drawRect(0, 0, side, side, p);
        float x = side * 0.76f, y = side * 0.30f, r = side * 0.40f;
        p.setShader(new RadialGradient(x, y, r * 1.5f, new int[]{color((h + 20) % 360, 0.45f, 1f, 92), 0}, null, Shader.TileMode.CLAMP));
        g.drawRect(0, 0, side, side, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(side * 0.008f);
        p.setShader(new LinearGradient(x - r, y - r, x + r, y + r, 0xB3FFFFFF, 0x14FFFFFF, Shader.TileMode.CLAMP));
        g.drawCircle(x, y, r, p);
        g.drawCircle(x, y, r * 0.62f, p);
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(Vision.IVORY);
        int in = Math.round(side * 0.10f);
        if (icon != 0) {
            android.graphics.drawable.Drawable d = c.getDrawable(icon);
            int s = Math.round(side * 0.30f);
            d.mutate().setTint(Vision.IVORY);
            d.setBounds(in, side - in - s, in + s, side - in);
            d.draw(g);
        } else {
            if (UiFonts.semibold(c) != null) p.setTypeface(UiFonts.semibold(c));
            p.setTextSize(side * 0.32f);
            p.setLetterSpacing(-0.03f);
            // An artist's picture is shown round: the initials keep to its middle.
            boolean round = key.startsWith(MusicLibrary.ARTIST);
            if (round) p.setTextAlign(Paint.Align.CENTER);
            g.drawText(initials(name), round ? side / 2f : in, round ? side / 2f - (p.ascent() + p.descent()) / 2 : side - in * 1.2f, p);
        }
        return b;
    }

    /** One colour for a picture, as 0xRRGGBB, or that of its name when it is grey. */
    static int tone(Bitmap b, String key, String name) {
        int n = 16;
        int[] px = new int[n * n];
        Bitmap small = Bitmap.createScaledBitmap(b, n, n, true);
        small.getPixels(px, 0, n, 0, 0, n, n);
        int t = HomeApps.tone(px);
        return t != 0 ? t : color(hue(key, name), 0.5f, 0.6f, 255) & 0xFFFFFF;
    }

    /** The picture as light: small, blurred until nothing in it can be told, for a page to stretch behind itself. */
    static Bitmap light(Bitmap b) {
        int w = 64, h = 36;
        // The middle band of the picture, in the shape of the screen.
        int bh = Math.max(1, b.getWidth() * h / w);
        Bitmap band = Bitmap.createBitmap(b, 0, Math.max(0, (b.getHeight() - bh) / 2), b.getWidth(), Math.min(bh, b.getHeight()));
        Bitmap small = Bitmap.createScaledBitmap(band, w, h, true);
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < 3; i++) blur(px, w, h, 7);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        // Dimmed here, once, so that the page has one picture to lay down and no veil over it.
        Bitmap page = Bitmap.createBitmap(w * 5, h * 5, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(page);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        c.drawBitmap(out, null, new android.graphics.Rect(0, 0, w * 5, h * 5), p);
        p.setShader(new LinearGradient(0, 0, w * 1.2f, h * 5, 0x8C000000, 0xF2000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w * 5, h * 5, p);
        return page;
    }

    /** One box blur, across then down; three of them look like a true one. */
    static void blur(int[] px, int w, int h, int r) {
        int[] line = new int[Math.max(w, h)];
        for (int y = 0; y < h; y++) pass(px, y * w, 1, w, r, line);
        for (int x = 0; x < w; x++) pass(px, x, w, h, r, line);
    }

    private static void pass(int[] px, int from, int step, int n, int r, int[] line) {
        for (int i = 0; i < n; i++) line[i] = px[from + i * step];
        int d = 2 * r + 1, cr = 0, cg = 0, cb = 0;
        for (int i = -r; i <= r; i++) {
            int p = line[Math.max(0, Math.min(n - 1, i))];
            cr += p >> 16 & 0xFF;
            cg += p >> 8 & 0xFF;
            cb += p & 0xFF;
        }
        for (int i = 0; i < n; i++) {
            px[from + i * step] = 0xFF000000 | cr / d << 16 | cg / d << 8 | cb / d;
            int out = line[Math.max(0, i - r)], in = line[Math.min(n - 1, i + r + 1)];
            cr += (in >> 16 & 0xFF) - (out >> 16 & 0xFF);
            cg += (in >> 8 & 0xFF) - (out >> 8 & 0xFF);
            cb += (in & 0xFF) - (out & 0xFF);
        }
    }
}
