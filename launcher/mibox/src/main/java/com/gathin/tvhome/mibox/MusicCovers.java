package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.Size;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The albums' pictures: the one inside the file, or the picture Android finds in its folder. Read once, away from the main
 * thread, and kept small. A file without one is remembered, so that it is not opened again. Main thread only.
 */
final class MusicCovers {
    interface Got {
        /** The picture, or null when the file has none. */
        void cover(Bitmap b);
    }

    /** Enough for the largest place it is shown at, 268 dp on a 1080p screen. */
    private static final int SIDE = 512, SMALL = 128, KEPT = 14 * 1024 * 1024;

    /** Holds the application context only. */
    @android.annotation.SuppressLint("StaticFieldLeak")
    private static MusicCovers instance;

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> kept = new LruCache<String, Bitmap>(KEPT) {
        @Override
        protected int sizeOf(String k, Bitmap b) {
            return b.getByteCount();
        }
    };
    private final Set<String> none = new HashSet<>();
    private final Map<String, List<Got>> asked = new HashMap<>();

    private MusicCovers(Context app) {
        this.app = app;
    }

    static synchronized MusicCovers get(Context c) {
        if (instance == null) instance = new MusicCovers(c.getApplicationContext());
        return instance;
    }

    /** The tracks of one album in one folder share a picture; without an album name, each has its own. */
    static String key(MusicLibrary.Track t) {
        String folder = t.path == null ? "" : new File(t.path).getParent();
        return t.album.isEmpty() ? t.uri.toString() : folder + "\n" + t.album;
    }

    Bitmap peek(MusicLibrary.Track t) {
        return peek(t, false);
    }

    Bitmap peek(MusicLibrary.Track t, boolean small) {
        return kept.get(small ? "small\n" + key(t) : key(t));
    }

    boolean hasNone(MusicLibrary.Track t) {
        return none.contains(key(t));
    }

    void load(MusicLibrary.Track t, Got to) {
        load(t, false, to);
    }

    /** Answers at once when it is known, else once the file has been read. {@code small}: for a line of a list. */
    void load(MusicLibrary.Track t, boolean small, Got to) {
        String of = key(t), key = small ? "small\n" + of : of;
        Bitmap b = kept.get(key);
        if (b != null || none.contains(of)) {
            to.cover(b);
            return;
        }
        if (!first(key, to)) return;
        work.execute(() -> {
            Bitmap found = read(t, small ? SMALL : SIDE);
            main.post(() -> {
                if (found == null) none.add(of);
                else kept.put(key, found);
                answer(key, found);
            });
        });
    }

    /** The picture drawn from a name, when it has been already. */
    Bitmap peekDrawn(String key, String name, int side) {
        return kept.get(drawnKey(key, name, side));
    }

    /** Draws it away from the main thread: a page shows a dozen at once, just as it comes in. */
    void draw(String key, String name, int icon, int side, Got to) {
        String k = drawnKey(key, name, side);
        Bitmap b = kept.get(k);
        if (b != null) {
            to.cover(b);
            return;
        }
        if (!first(k, to)) return;
        work.execute(() -> {
            Bitmap made = MusicArt.draw(app, key, name, icon, side);
            main.post(() -> {
                kept.put(k, made);
                answer(k, made);
            });
        });
    }

    private static String drawnKey(String key, String name, int side) {
        return "\u2605" + side + key + "\n" + name;
    }

    /** Notes who waits for a picture; false when it is on its way already. */
    private boolean first(String key, Got to) {
        List<Got> waiting = asked.get(key);
        boolean first = waiting == null;
        if (first) asked.put(key, waiting = new ArrayList<>());
        waiting.add(to);
        return first;
    }

    private void answer(String key, Bitmap b) {
        List<Got> all = asked.remove(key);
        if (all != null) for (Got g : all) g.cover(b);
    }

    /** The light a picture gives a page, made away from the main thread. */
    void light(Bitmap of, java.util.function.Consumer<Bitmap> to) {
        work.execute(() -> {
            Bitmap b = MusicArt.light(of);
            main.post(() -> to.accept(b));
        });
    }

    /** A drive was plugged in or taken out: what had no picture may have one now. */
    void forget() {
        none.clear();
    }

    private Bitmap read(MusicLibrary.Track t, int side) {
        try {
            if (Build.VERSION.SDK_INT >= 29) return app.getContentResolver().loadThumbnail(t.uri, new Size(side, side), null);
            MediaMetadataRetriever m = new MediaMetadataRetriever();
            try {
                m.setDataSource(app, t.uri);
                byte[] p = m.getEmbeddedPicture();
                if (p == null) return null;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(p, 0, p.length, o);
                o.inSampleSize = 1;
                while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= side) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                return BitmapFactory.decodeByteArray(p, 0, p.length, o);
            } finally {
                m.release();
            }
        } catch (java.io.IOException | RuntimeException e) {
            return null;   // no picture, or a file Android cannot open: both are common, and neither is a fault
        }
    }
}
