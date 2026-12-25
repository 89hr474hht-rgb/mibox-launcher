package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.LruCache;
import android.view.View;

import com.gathin.launchos.design.Motion;

import java.util.Arrays;

/**
 * The whole background of a page: the picture of the title shown, with the shades that keep the text readable, fading
 * from one title to the next. A wide picture fills the screen; a poster sits on the right, melting into the page; a
 * title without any gets a colour of its own ({@link Tint}).
 *
 * <p>Picture and shades are put together once, away from the main thread, into a single opaque picture at half the
 * screen's size: the page then costs the GPU one plain layer per frame (two during a fade) where the same thing made
 * of stacked views took six. Nothing needs to be drawn under it. The left edge, where the rail sits, is always the
 * page's plain colour.
 */
public final class Backdrop extends View {
    private static final long FADE_MS = 320;
    /** Pages made lately, by what they show: coming back to a title costs nothing (2 MB each). */
    private static final LruCache<String, Bitmap> MADE = new LruCache<>(4);

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect box = new Rect();
    private final int page;
    private Bitmap below, above;
    private float shown = 1f;
    private ValueAnimator fade;
    private String key = "";
    private volatile int request;

    public Backdrop(Context c, AttributeSet attrs) {
        super(c, attrs);
        page = c.getColor(R.color.page);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    public boolean isOpaque() {
        return true;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        box.set(0, 0, w, h);
    }

    /** Shows the first picture of that title that can be read among urls (a wide one first, then the poster). */
    void of(String title, String... urls) {
        String wanted = title + "|" + Arrays.toString(urls);
        if (wanted.equals(key)) return;
        key = wanted;
        int r = ++request;
        Bitmap made = MADE.get(wanted);
        if (made != null) {
            put(made);
            return;
        }
        int width = getResources().getDisplayMetrics().widthPixels / 2;
        int height = getResources().getDisplayMetrics().heightPixels / 2;
        Context app = getContext().getApplicationContext();
        Images.execute(() -> {
            if (r != request) return;
            Bitmap b;
            try {
                b = make(Images.first(app, urls, width), title, width, height, page);
            } catch (OutOfMemoryError e) {
                Logs.failed("Backdrop.make", e);
                return;
            }
            b.prepareToDraw();
            Bg.MAIN.post(() -> {
                MADE.put(wanted, b);
                if (r == request) put(b);
            });
        });
    }

    void clear() {
        request++;
        key = "";
        put(null);
    }

    static void clearMemory() {
        MADE.evictAll();
    }

    private void put(Bitmap b) {
        if (fade != null) fade.cancel();
        below = above;
        above = b;
        if (!Motion.on() || !isShown()) {
            shown = 1f;
            below = null;
            invalidate();
            return;
        }
        shown = 0f;
        fade = ValueAnimator.ofFloat(0f, 1f).setDuration(FADE_MS);
        fade.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            if (shown >= 1f) below = null;
            invalidate();
        });
        fade.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (shown < 1f || above == null) {
            if (below == null) canvas.drawColor(page);
            else {
                paint.setAlpha(255);
                canvas.drawBitmap(below, null, box, paint);
            }
        }
        if (above == null) return;
        paint.setAlpha(Math.round(255 * shown));
        canvas.drawBitmap(above, null, box, paint);
    }

    /** The page's picture: src (null: the title's own colours) under the two shades, opaque. Not on the main thread. */
    private static Bitmap make(Bitmap src, String title, int w, int h, int page) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setHasAlpha(false);
        Canvas c = new Canvas(out);
        c.drawColor(page);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        int clear = page & 0x00FFFFFF;
        if (src == null) {
            Drawable d = Tint.page(title);
            d.setBounds(0, 0, w, h);
            d.draw(c);
        } else if (src.getWidth() >= src.getHeight()) {
            picture(c, src, 0, w, h, p);
        } else {
            int left = Math.round(w * 0.38f);
            picture(c, src, left, w, h, p);
            // A poster melts into the page on its left instead of ending on an edge.
            shade(c, p, left, 0, left + (w - left) * 0.55f, 0, w, h, new int[]{page, clear | 0x80000000, clear}, 0.45f);
        }
        // The text's side, then rising from the foot where the cards are.
        shade(c, p, 0, 0, w, 0, w, h, new int[]{page, page, clear | 0xE8000000, clear | 0x80000000, clear}, 0.10f, 0.24f, 0.5f);
        shade(c, p, 0, h, 0, 0, w, h, new int[]{page, clear | 0xC4000000, clear | 0x14000000}, 0.5f);
        return out;
    }

    /** src filling the height and the width from left on, cut to it. */
    private static void picture(Canvas c, Bitmap src, int left, int w, int h, Paint p) {
        float s = Math.max((w - left) / (float) src.getWidth(), h / (float) src.getHeight());
        Matrix m = new Matrix();
        m.setScale(s, s);
        // Faces are in the upper part of a picture more often than in the lower one.
        m.postTranslate(left + (w - left - src.getWidth() * s) / 2, (h - src.getHeight() * s) * 0.35f);
        c.save();
        c.clipRect(left, 0, w, h);
        c.drawBitmap(src, m, p);
        c.restore();
    }

    private static void shade(Canvas c, Paint p, float x0, float y0, float x1, float y1, int w, int h, int[] colours,
                              float... between) {
        float[] at = new float[colours.length];
        System.arraycopy(between, 0, at, 1, between.length);
        at[at.length - 1] = 1f;
        p.setShader(new LinearGradient(x0, y0, x1, y1, colours, at, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
