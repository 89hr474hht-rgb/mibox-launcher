package com.gathin.tvhome.mibox;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

/**
 * What LaunchOS TV shares with the home screen: the film or episode under way, and the answers to a search. It only
 * answers an app signed with the same key; without it (not installed, too old, nothing under way) there is simply
 * nothing to show. Call from a background thread.
 */
final class TvLink {
    static final String PKG = "com.gathin.launchos.tv";
    private static final String OPEN = "com.gathin.launchos.tv.OPEN";

    static final class Item {
        String id, kind, title, subtitle;
        long position, duration;
        Bitmap art;
    }

    private TvLink() {
    }

    private static Uri.Builder base() {
        return new Uri.Builder().scheme("content").authority("com.gathin.launchos.tv.vision");
    }

    static Item resume(Context c) {
        List<Item> l = read(c, base().appendPath("resume").build());
        return l.isEmpty() ? null : l.get(0);
    }

    static List<Item> search(Context c, String words) {
        return read(c, base().appendPath("search").appendQueryParameter("q", words).build());
    }

    private static List<Item> read(Context c, Uri uri) {
        List<Item> out = new ArrayList<>();
        try (Cursor k = c.getContentResolver().query(uri, null, null, null, null)) {
            if (k == null) return out;
            int id = k.getColumnIndex("id"), kind = k.getColumnIndex("kind"), title = k.getColumnIndex("title"), sub = k.getColumnIndex("subtitle"),
                    pos = k.getColumnIndex("position"), dur = k.getColumnIndex("duration"), art = k.getColumnIndex("art");
            if (id < 0 || kind < 0 || title < 0) return out;
            while (k.moveToNext() && out.size() < 20) {
                Item i = new Item();
                i.id = k.getString(id);
                i.kind = k.getString(kind);
                i.title = k.getString(title);
                i.subtitle = sub < 0 ? null : k.getString(sub);
                i.position = pos < 0 ? 0 : k.getLong(pos);
                i.duration = dur < 0 ? 0 : k.getLong(dur);
                byte[] jpeg = art < 0 ? null : k.getBlob(art);
                if (jpeg != null) i.art = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                if (i.id != null && i.title != null) out.add(i);
            }
        } catch (RuntimeException e) {
            Logs.failed("TvLink.read", e);
        }
        return out;
    }

    static void open(Context c, String kind, String id) {
        try {
            c.startActivity(new Intent(OPEN).setPackage(PKG).putExtra("kind", kind).putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException e) {
            Logs.failed("TvLink.open", e);
        }
    }

    /** "Reste 42 min", or how long is left in hours. */
    static String left(long position, long duration) {
        long min = Math.max(1, (duration - position + 59_999) / 60_000);
        return min < 60 ? "Reste " + min + " min" : "Reste " + min / 60 + " h " + (min % 60 < 10 ? "0" : "") + min % 60;
    }
}
