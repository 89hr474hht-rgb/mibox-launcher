package com.gathin.tvhome.mibox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** What each tab of the Vision home lists, and in which order. Plain Java, tested on the JVM. */
final class HomeApps {
    static final int RECENT_MAX = 12, FAVORITES_FIRST_RUN = 8;

    static final class App {
        /** The short flattened component: what favourites and recents are kept as. */
        final String id, pkg, name;
        /** ApplicationInfo's category, -1 when the app gives none. */
        final int category;
        /** What its picture is kept under: the APK's place changes with every update, so the new banner is read. */
        final String picture;

        App(String id, String pkg, String name, int category) {
            this(id, pkg, name, category, "");
        }

        App(String id, String pkg, String name, int category, String apk) {
            this.picture = id + "@" + apk;
            this.id = id;
            this.pkg = pkg;
            this.name = name;
            this.category = category;
        }
    }

    /** ApplicationInfo.CATEGORY_AUDIO and CATEGORY_VIDEO. */
    private static final int AUDIO = 1, VIDEO = 2;
    private static final List<String> VIDEO_WORDS = Arrays.asList("netflix", "youtube.tv", "amazonvideo", "disney", "canal", "molotov",
            "sfr.androidtv", "launchos.tv", "plex", "kodi", "vlc", "arte", "francetv", "tf1", "m6", "twitch", "video", "apple.atve", "crunchyroll", "max");
    private static final List<String> MUSIC_WORDS = Arrays.asList("music", "spotify", "deezer", "radio", "tidal", "qobuz", "soundcloud", "podcast");

    private HomeApps() {
    }

    static boolean music(App a) {
        return a.category == AUDIO || has(a.pkg, MUSIC_WORDS) || a.id.endsWith("MusicActivity");
    }

    static boolean video(App a) {
        return !music(a) && (a.category == VIDEO || has(a.pkg, VIDEO_WORDS));
    }

    private static boolean has(String pkg, List<String> words) {
        String p = pkg.toLowerCase(Locale.ROOT);
        for (String w : words) if (p.contains(w)) return true;
        return false;
    }

    /** The apps of a tab. {@code all} comes in the order "Toutes" shows. */
    static List<App> tab(String tab, List<App> all, List<String> favorites, List<String> recents) {
        List<App> out = new ArrayList<>();
        if ("favoris".equals(tab)) return pick(all, favorites);
        if ("recentes".equals(tab)) return pick(all, recents);
        for (App a : all) {
            if ("video".equals(tab) ? video(a) : !"musique".equals(tab) || music(a)) out.add(a);
        }
        return out;
    }

    private static List<App> pick(List<App> all, List<String> ids) {
        List<App> out = new ArrayList<>();
        for (String id : ids) for (App a : all) if (a.id.equals(id)) out.add(a);
        return out;
    }

    private static final java.util.Set<String> KEPT = new java.util.HashSet<>(java.util.Arrays.asList("com.sfr.androidtv.launcher",
            "com.sfr.androidtv.selfcare", "com.netflix.ninja", "com.google.android.youtube.tv", "com.google.android.youtube.tvmusic",
            "com.amazon.amazonvideo.livingroom", "com.google.android.tv.remote.service", "com.gathin.launchos.tv"));

    /** Whether the menu of an app offers to uninstall it. */
    static boolean removable(String pkg, boolean system) {
        return !system && !KEPT.contains(pkg);
    }

    /** The first favourites: the order the family already has on the classic home, then what is installed. */
    static List<String> firstFavorites(List<String> classicOrder, List<App> all) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String id : classicOrder) for (App a : all) if (a.id.equals(id)) out.add(id);
        for (App a : all) if (video(a)) out.add(a.id);
        for (App a : all) out.add(a.id);
        List<String> list = new ArrayList<>(out);
        return new ArrayList<>(list.subList(0, Math.min(FAVORITES_FIRST_RUN, list.size())));
    }

    /** Upstream's order file (Order): a header, the dock lines, then one component per line. */
    static List<String> classicOrder(Collection<String> lines) {
        List<String> out = new ArrayList<>();
        for (String l : lines) {
            String s = l.trim();
            if (s.indexOf('/') > 0 && s.indexOf(' ') < 0) out.add(s);
        }
        return out;
    }

    /** {@code id} opened just now: first, once, and never more than {@link #RECENT_MAX}. */
    static List<String> opened(List<String> recents, String id) {
        List<String> out = new ArrayList<>(recents);
        out.remove(id);
        out.add(0, id);
        while (out.size() > RECENT_MAX) out.remove(out.size() - 1);
        return out;
    }

    /** Moves one favourite by {@code by} places; the others keep their order. */
    static List<String> moved(List<String> favorites, String id, int by) {
        List<String> out = new ArrayList<>(favorites);
        int from = out.indexOf(id);
        if (from < 0) return out;
        out.remove(from);
        out.add(Math.max(0, Math.min(out.size(), from + by)), id);
        return out;
    }

    static List<String> split(String stored) {
        List<String> out = new ArrayList<>();
        if (stored != null) for (String s : stored.split("\n")) if (!s.trim().isEmpty() && !out.contains(s.trim())) out.add(s.trim());
        return out;
    }

    static String join(List<String> ids) {
        return String.join("\n", ids);
    }

    /** One colour for a picture: the mean of its coloured pixels, weighted by how coloured they are; 0 when it is grey. */
    static int tone(int[] px) {
        double r = 0, g = 0, b = 0, w = 0;
        for (int p : px) {
            if ((p >>> 24) < 128) continue;
            int pr = (p >> 16) & 0xFF, pg = (p >> 8) & 0xFF, pb = p & 0xFF;
            int max = Math.max(pr, Math.max(pg, pb)), min = Math.min(pr, Math.min(pg, pb));
            double k = max < 40 ? 0 : (double) (max - min) / max;
            k *= k;
            r += pr * k;
            g += pg * k;
            b += pb * k;
            w += k;
        }
        if (w < px.length * 0.01) return 0;
        return (int) (r / w) << 16 | (int) (g / w) << 8 | (int) (b / w);
    }
}
