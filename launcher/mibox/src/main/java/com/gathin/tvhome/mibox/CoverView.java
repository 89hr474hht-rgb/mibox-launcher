package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;

/** The picture of a collection or a track: the real one when a file has it, else the one drawn from its name. */
@SuppressLint("ViewConstructor")
final class CoverView extends ImageView {
    private static final int DRAWN = 320;
    private String shows = "";
    private boolean small;
    private java.util.function.Consumer<Bitmap> told;

    /** {@code round}: the corners' radius in dp, negative for a circle. */
    CoverView(Context c, float round) {
        super(c);
        setScaleType(ScaleType.CENTER_CROP);
        setBackgroundColor(0xFF14171D);
        float r = round * Vision.dp(c);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r < 0 ? v.getHeight() / 2f : r);
            }
        });
        setClipToOutline(true);
    }

    /** For a line of a list: a picture of its own small size, many of which can be kept. */
    CoverView small() {
        small = true;
        return this;
    }

    /** Hears of every new picture, once it is there. */
    void tell(java.util.function.Consumer<Bitmap> to) {
        told = to;
    }

    void show(MusicLibrary.Collection c) {
        MusicLibrary.Track t = c.tracks.isEmpty() || MusicLibrary.FAVORITES.equals(c.key) || MusicLibrary.ALL.equals(c.key) ? null : c.tracks.get(0);
        show(c.key, c.name, t, MusicLibrary.FAVORITES.equals(c.key) ? R.drawable.mibox_ic_heart : MusicLibrary.ALL.equals(c.key) ? R.drawable.mibox_ic_music : 0);
    }

    /** A track; without a picture it gets that of its album, or its own when it says none. */
    void show(MusicLibrary.Track t) {
        show("", t.album.isEmpty() ? t.title : t.album, t, 0);
    }

    private void show(String key, String name, MusicLibrary.Track t, int icon) {
        String want = key + "\n" + name + "\n" + (t == null ? "" : MusicCovers.key(t));
        if (want.equals(shows)) return;
        shows = want;
        MusicCovers covers = MusicCovers.get(getContext());
        Bitmap now = t == null ? null : covers.peek(t, small);
        if (now != null) {
            put(now, false);
            return;
        }
        int side = small ? DRAWN / 2 : DRAWN;
        boolean drawn = t == null || covers.hasNone(t);
        if (drawn && (now = covers.peekDrawn(key, name, side)) != null) {
            put(now, false);
            return;
        }
        animate().cancel();
        setImageDrawable(null);
        Runnable ask = () -> {
            // A line gone by in the meantime does not have its file opened for nothing.
            if (!want.equals(shows)) return;
            MusicCovers.Got late = b -> {
                if (want.equals(shows)) put(b, true);
            };
            if (drawn) covers.draw(key, name, icon, side, late);
            else covers.load(t, small, b -> {
                if (b != null) late.cover(b);
                else if (want.equals(shows)) covers.draw(key, name, icon, side, late);
            });
        };
        if (small) postDelayed(ask, 90);
        else ask.run();
    }

    private void put(Bitmap b, boolean late) {
        setImageBitmap(b);
        if (late && isShown() && Vision.moves(getContext())) {
            setImageAlpha(0);
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofInt(0, 255).setDuration(200);
            a.addUpdateListener(x -> setImageAlpha((int) x.getAnimatedValue()));
            a.start();
        } else {
            setImageAlpha(255);
        }
        if (told != null) told.accept(b);
    }
}
