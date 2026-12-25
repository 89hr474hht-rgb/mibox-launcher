package com.gathin.launchos.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Logos and posters: fetched once (with a generic User-Agent, as they often sit on third-party hosts), scaled down to
 * the size they are shown at, kept in memory (an eighth of the app's heap, 32 MB at most) and on disk in cacheDir/img, at most
 * {@link #DISK_CAP} (the least recently used files go first, {@link DiskCachePolicy}). Work runs on its own pool of three
 * threads, which skips what scrolled away meanwhile and hands each picture to the GPU itself, so the frame that first
 * shows it has nothing to upload; results come back on the main thread.
 */
final class Images {
    private static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    /** The pictures kept on disk, at most. */
    static final long DISK_CAP = 64L * 1024 * 1024;
    /** The disk cache is measured again after this many new files. */
    private static final int TRIM_EVERY = 32;
    private static int written = TRIM_EVERY;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final LruCache<String, Bitmap> MEMORY =
            new LruCache<String, Bitmap>((int) Math.min(Runtime.getRuntime().maxMemory() / 8, 32L * 1024 * 1024)) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };

    private static final java.util.regex.Pattern WEB = java.util.regex.Pattern.compile("(?i)^https?://.*");

    private Images() {
    }

    private static boolean web(String url) {
        return url != null && !url.isEmpty() && WEB.matcher(url).matches();
    }

    /** Something that draws a picture itself ({@link CardView}). Main thread, {@link #wants} aside. */
    interface Target {
        /** The picture asked for; now: it was in memory already (no fade); null: there is none. */
        void picture(Bitmap b, boolean now);

        /** Any thread: whether that address is still the one asked for. */
        boolean wants(String url);
    }

    /** The picture at url, sized for widthPx, for a view that draws it itself; false when it is still on its way. */
    static boolean load(Context context, Target target, String url, int widthPx) {
        if (!web(url)) {
            target.picture(null, true);
            return true;
        }
        String key = url + "@" + widthPx;
        Bitmap hit = MEMORY.get(key);
        if (hit != null) {
            target.picture(hit, true);
            return true;
        }
        Context app = context.getApplicationContext();
        POOL.execute(() -> {
            if (!target.wants(url)) return;   // scrolled away while it waited for its turn
            Bitmap b = fetch(app, url, widthPx);
            if (b != null) MEMORY.put(key, b);
            Bg.MAIN.post(() -> {
                if (target.wants(url)) target.picture(b, false);
            });
        });
        return false;
    }

    /** The first of these pictures that can be read, not kept in memory: its user makes something else of it. Any
     * thread but the main one. */
    static Bitmap first(Context context, String[] urls, int widthPx) {
        for (String url : urls) {
            Bitmap b = web(url) ? fetch(context.getApplicationContext(), url, widthPx) : null;
            if (b != null) return b;
        }
        return null;
    }

    /** Work about pictures, on their own threads. */
    static void execute(Runnable r) {
        POOL.execute(r);
    }

    /** Shows the image at url in view, sized for widthPx; clears the view when url is empty or fails. */
    static void load(ImageView view, String url, int widthPx) {
        load(view, url, widthPx, null);
    }

    /** Same, with a view (initials) shown in place of the image until it is there, and hidden once it is. */
    static void load(ImageView view, String url, int widthPx, android.view.View fallback) {
        load(view, url, widthPx, fallback, null);
    }

    /**
     * Same, with a skeleton (loading) shown while the image is on its way; the fallback then only shows when there
     * is no image at all.
     */
    static void load(ImageView view, String url, int widthPx, android.view.View fallback, android.view.View loading) {
        view.setTag(R.id.image_url, url);
        boolean valid = web(url);
        String key = valid ? url + "@" + widthPx : null;
        Bitmap hit = key == null ? null : MEMORY.get(key);
        if (loading != null) loading.setVisibility(valid && hit == null ? android.view.View.VISIBLE : android.view.View.GONE);
        if (fallback != null) {
            fallback.setVisibility(hit != null || (loading != null && valid) ? android.view.View.INVISIBLE
                    : android.view.View.VISIBLE);
        }
        if (!valid) {
            view.setImageDrawable(null);
            return;
        }
        if (hit != null) {
            view.setImageBitmap(hit);
            return;
        }
        view.setImageDrawable(null);
        Context app = view.getContext().getApplicationContext();
        POOL.execute(() -> {
            Bitmap b = fetch(app, url, widthPx);
            if (b != null) MEMORY.put(key, b);
            Bg.MAIN.post(() -> {
                if (!url.equals(view.getTag(R.id.image_url))) return;
                if (loading != null) loading.setVisibility(android.view.View.GONE);
                if (b != null) {
                    view.setImageBitmap(b);
                    if (fallback != null) fallback.setVisibility(android.view.View.INVISIBLE);
                    view.setAlpha(0f);
                    view.animate().alpha(1f).setDuration(180).start();
                } else if (fallback != null) {
                    fallback.setVisibility(android.view.View.VISIBLE);
                }
            });
        });
    }

    static void clearMemory() {
        MEMORY.evictAll();
    }

    /** Background thread. */
    static long diskBytes(Context context) {
        long total = 0;
        File[] files = new File(context.getCacheDir(), "img").listFiles();
        if (files != null) for (File f : files) total += f.length();
        return total;
    }

    /** Background thread. */
    static void clearDisk(Context context) {
        File[] files = new File(context.getCacheDir(), "img").listFiles();
        if (files == null) return;
        for (File f : files) {
            if (!f.delete()) f.deleteOnExit();
        }
    }

    private static Bitmap fetch(Context app, String url, int widthPx) {
        File dir = new File(app.getCacheDir(), "img");
        File file = new File(dir, sha1(url));
        byte[] data = null;
        if (file.exists()) {
            try {
                data = java.nio.file.Files.readAllBytes(file.toPath());
                // Used again: it moves to the back of the eviction queue.
                if (!file.setLastModified(System.currentTimeMillis())) Logs.missing("Images.touch", "mtime");
            } catch (java.io.IOException e) {
                Logs.failed("Images.read", e);
            }
        }
        if (data == null) {
            try {
                data = Http.get(url, MAX_IMAGE_BYTES, Http.GENERIC_AGENT);
            } catch (XtreamException e) {
                return null;
            }
            if (dir.isDirectory() || dir.mkdirs()) {
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(data);
                } catch (java.io.IOException e) {
                    Logs.failed("Images.write", e);
                }
                trimSoon(dir);
            }
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0) return null;
        int sample = 1;
        while (o.outWidth / (sample * 2) >= widthPx) sample *= 2;
        int width = o.outWidth / sample;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        if (width > widthPx) {
            // Halving alone leaves up to four times the pixels shown: the decoder scales the rest of the way.
            o.inScaled = true;
            o.inDensity = width;
            o.inTargetDensity = widthPx;
        }
        try {
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (b != null) {
                b.setDensity(Bitmap.DENSITY_NONE);
                b.prepareToDraw();
            }
            return b;
        } catch (OutOfMemoryError e) {
            Logs.failed("Images.decode", e);
            return null;
        }
    }

    /**
     * A picture already on disk as a small JPEG for the home screen, at most maxBytes; null when it was never shown
     * here (nothing is downloaded for that) or cannot be made that small. Any thread but the main one.
     */
    static byte[] thumbnail(Context c, String url, int widthPx, int maxBytes) {
        if (url == null || url.isEmpty()) return null;
        File file = new File(new File(c.getCacheDir(), "img"), sha1(url));
        if (!file.isFile() || file.length() > MAX_IMAGE_BYTES) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), o);
        if (o.outWidth <= 0) return null;
        int sample = 1;
        while (o.outWidth / (sample * 2) >= widthPx) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        try {
            Bitmap b = BitmapFactory.decodeFile(file.getPath(), o);
            if (b == null) return null;
            if (b.getWidth() > widthPx) {
                b = Bitmap.createScaledBitmap(b, widthPx, Math.max(1, b.getHeight() * widthPx / b.getWidth()), true);
            }
            for (int quality = 82; quality >= 40; quality -= 14) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(maxBytes);
                b.compress(Bitmap.CompressFormat.JPEG, quality, out);
                if (out.size() <= maxBytes) return out.toByteArray();
            }
        } catch (OutOfMemoryError e) {
            Logs.failed("Images.thumbnail", e);
        }
        return null;
    }

    /** After every {@link #TRIM_EVERY} new files (and the first), brings the disk cache back under its cap. */
    private static void trimSoon(File dir) {
        synchronized (Images.class) {
            if (++written < TRIM_EVERY) return;
            written = 0;
            File[] files = dir.listFiles();
            if (files == null) return;
            List<DiskCachePolicy.Entry> list = new ArrayList<>(files.length);
            for (File f : files) list.add(new DiskCachePolicy.Entry(f.getName(), f.length(), f.lastModified()));
            for (String name : DiskCachePolicy.evict(list, DISK_CAP)) {
                if (!new File(dir, name).delete()) Logs.missing("Images.trim", "delete");
            }
        }
    }

    private static String sha1(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format(java.util.Locale.ROOT, "%02x", x));
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
