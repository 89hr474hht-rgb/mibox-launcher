package com.gathin.launchos.tv;

import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.gathin.launchos.design.Motion;

/**
 * The picture behind a page, crossfading from one title to the next. A wide picture fills the screen; a poster
 * (taller than wide) sits on the right two thirds, the scrims fading it into the page; a title without any gets a
 * colour of its own ({@link Tint}).
 */
final class Backdrop {
    private static final long FADE_MS = 650;

    private final ImageView a, b;
    private boolean aOnTop;
    private String shown;
    private String title = "";
    private int request;

    Backdrop(ImageView a, ImageView b) {
        this.a = a;
        this.b = b;
    }

    /** Shows the first picture of that title that loads among urls (a wide one first, then the poster). */
    void of(String title, String... urls) {
        this.title = title;
        show(urls);
    }

    private void show(String... urls) {
        String url = null;
        for (String u : urls) {
            if (u != null && !u.isEmpty()) {
                url = u;
                break;
            }
        }
        if (url == null) {
            blank();
            return;
        }
        if (url.equals(shown)) return;
        int r = ++request;
        String first = url;
        int width = a.getResources().getDisplayMetrics().widthPixels;
        Images.get(a.getContext(), first, width / 2, bitmap -> {
            if (r != request) return;
            if (bitmap == null) {
                // The wide picture failed: try the next one.
                String[] rest = rest(urls, first);
                if (rest.length > 0) show(rest);
                else blank();
                return;
            }
            boolean wide = bitmap.getWidth() >= bitmap.getHeight();
            put(first, new android.graphics.drawable.BitmapDrawable(a.getResources(), wide ? bitmap : fadeLeft(bitmap)), wide);
        });
    }

    private static String[] rest(String[] urls, String failed) {
        java.util.List<String> l = new java.util.ArrayList<>();
        boolean after = false;
        for (String u : urls) {
            if (after && u != null && !u.isEmpty() && !u.equals(failed)) l.add(u);
            if (failed.equals(u)) after = true;
        }
        return l.toArray(new String[0]);
    }

    void clear() {
        request++;
        shown = null;
        fade(a, 0f);
        fade(b, 0f);
    }

    /** No picture: the title's own colours. */
    private void blank() {
        String key = "title:" + title;
        if (key.equals(shown)) return;
        request++;
        put(key, Tint.page(title), true);
    }

    private static void fade(View v, float alpha) {
        v.animate().cancel();
        if (Motion.on()) v.animate().alpha(alpha).scaleX(1f).scaleY(1f).setDuration(FADE_MS).start();
        else v.setAlpha(alpha);
    }

    private void put(String key, Drawable picture, boolean wide) {
        shown = key;
        ImageView in = aOnTop ? b : a, out = aOnTop ? a : b;
        aOnTop = !aOnTop;
        android.view.ViewGroup parent = (android.view.ViewGroup) in.getParent();
        // The two pictures stay at the bottom of the page, the new one above the old; the scrims stay above both.
        in.animate().cancel();
        out.animate().cancel();
        parent.removeView(in);
        parent.addView(in, 1);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) in.getLayoutParams();
        // Before the first layout the page has no width yet: the screen's is the same.
        int pageWidth = parent.getWidth() > 0 ? parent.getWidth() : parent.getResources().getDisplayMetrics().widthPixels;
        lp.width = wide ? FrameLayout.LayoutParams.MATCH_PARENT : Math.round(pageWidth * 0.62f);
        in.setLayoutParams(lp);
        in.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // A colour has no size of its own to crop to: it is the view's background.
        in.setBackground(picture instanceof android.graphics.drawable.GradientDrawable ? picture : null);
        in.setImageDrawable(picture instanceof android.graphics.drawable.GradientDrawable ? null : picture);
        in.setAlpha(0f);
        in.setScaleX(Motion.on() ? 1.04f : 1f);
        in.setScaleY(Motion.on() ? 1.04f : 1f);
        fade(in, 1f);
        fade(out, 0f);
    }

    /** A poster's copy whose left part fades out, so it melts into the page instead of ending on an edge. */
    private static Bitmap fadeLeft(Bitmap src) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(out);
        c.drawBitmap(src, 0, 0, null);
        android.graphics.Paint mask = new android.graphics.Paint();
        mask.setShader(new android.graphics.LinearGradient(0, 0, src.getWidth() * 0.55f, 0,
                new int[]{0x00000000, 0x80000000, 0xFF000000}, new float[]{0f, 0.45f, 1f},
                android.graphics.Shader.TileMode.CLAMP));
        mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
        c.drawRect(0, 0, src.getWidth(), src.getHeight(), mask);
        return out;
    }
}
