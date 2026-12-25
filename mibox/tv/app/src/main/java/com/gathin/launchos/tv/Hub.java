package com.gathin.launchos.tv;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * What the modules of Films, Séries and Accueil hold, from the lists alone: a top 10 of the novelties, the best rated,
 * the genres and the decades as tiles, what exists in 4K, a title at random. Pure, any thread: a provider's list can
 * hold tens of thousands of titles, so this never runs on the main one. The lists come from {@link Access}, already
 * without what may not be shown.
 */
final class Hub {
    /** A colour to choose instead of a title: a genre ("Comédie") or a decade ("1990"), and how many titles it opens. */
    static final class Tile {
        final String key;
        final int count;

        Tile(String key, int count) {
            this.key = key;
            this.count = count;
        }
    }

    /** Above this a rating is a panel's default (10 for whatever nobody rated) more often than a masterpiece. */
    static final float TOO_GOOD = 9.5f;
    static final int TOP = 10;
    /** The top 10 is taken from that many of the newest titles. */
    private static final int TOP_FROM = 150;
    private static final int TILES = 14;
    /** A tile that would open on a title or two is not worth a stop. */
    private static final int TILE_MIN = 2;

    private Hub() {
    }

    // ---- lists of titles ----

    /** The newest first (left in the panel's order when it dates nothing), at most max. */
    static List<Item> newest(List<Item> items, int max) {
        List<Item> l = new ArrayList<>(items);
        boolean dated = false;
        for (Item i : l) dated |= i.added > 0;
        if (dated) l.sort((a, b) -> Long.compare(b.added, a.added));
        return cap(l, max);
    }

    /** The best rated first, the newest first among equals; titles nobody rated are left out. */
    static List<Item> best(List<Item> items, int max) {
        List<Item> l = new ArrayList<>();
        for (Item i : items) if (rated(i)) l.add(i);
        l.sort((a, b) -> a.rating != b.rating ? Float.compare(b.rating, a.rating) : Long.compare(b.added, a.added));
        return cap(once(l), max);
    }

    /** The ten best rated of the newest titles; empty when there are not ten. */
    static List<Item> top(List<Item> items) {
        List<Item> l = best(newest(items, TOP_FROM), TOP);
        return l.size() < TOP ? new ArrayList<>() : l;
    }

    static List<Item> uhd(List<Item> items, int max) {
        List<Item> l = new ArrayList<>();
        for (Item i : items) if (i.tag.equalsIgnoreCase("4K") || i.tag.equalsIgnoreCase("UHD")) l.add(i);
        return newest(once(l), max);
    }

    /**
     * A well rated title at random (any title with a picture when none is rated), not the one shown now; null when
     * there is nothing else.
     */
    static Item surprise(List<Item> items, String notId, long seed) {
        List<Item> good = new ArrayList<>(), any = new ArrayList<>();
        for (Item i : items) {
            if (i.id.equals(notId) || i.image.isEmpty() && i.backdrop.isEmpty()) continue;
            any.add(i);
            if (rated(i) && i.rating >= 7) good.add(i);
        }
        List<Item> from = good.isEmpty() ? any : good;
        return from.isEmpty() ? null : from.get(new Random(seed).nextInt(from.size()));
    }

    private static boolean rated(Item i) {
        return i.rating > 0 && i.rating <= TOO_GOOD;
    }

    /** The same title is often in several groups under other ids: the first one stays. */
    static List<Item> once(List<Item> items) {
        Set<String> seen = new HashSet<>();
        List<Item> out = new ArrayList<>(items.size());
        for (Item i : items) if (i.key.isEmpty() || seen.add(i.key + "|" + i.year)) out.add(i);
        return out;
    }

    private static List<Item> cap(List<Item> l, int max) {
        return l.size() > max ? new ArrayList<>(l.subList(0, max)) : l;
    }

    /** The titles of each group, in the panel's order. */
    static Map<String, List<Item>> byGroup(List<Item> items) {
        Map<String, List<Item>> out = new HashMap<>();
        for (Item i : items) out.computeIfAbsent(i.categoryId, k -> new ArrayList<>()).add(i);
        return out;
    }

    // ---- decades ----

    /** 1990 for 1994; 0 when the year is unknown or cannot be one. */
    static int decade(int year) {
        return year < 1900 || year > 2100 ? 0 : year / 10 * 10;
    }

    /** The decades there are titles of, the latest first; none when they are all of the same one. */
    static List<Tile> decades(List<Item> items) {
        Map<Integer, Integer> n = new HashMap<>();
        for (Item i : items) if (decade(i.year) > 0) n.merge(decade(i.year), 1, Integer::sum);
        List<Integer> l = new ArrayList<>(n.keySet());
        l.sort(Collections.reverseOrder());
        List<Tile> out = new ArrayList<>();
        for (int d : l) if (n.get(d) >= TILE_MIN) out.add(new Tile(String.valueOf(d), n.get(d)));
        return out.size() < 2 ? new ArrayList<>() : out;
    }

    // ---- genres ----

    /** A genre's name, then the words (folded) that say it in panels' lists and in their groups' names. */
    private static final String[][] GENRES = {
            {"Action", "action"}, {"Aventure", "aventure", "aventures", "adventure"},
            {"Comédie", "comedie", "comedies", "comedy", "humour"}, {"Drame", "drame", "drames", "drama"},
            {"Thriller", "thriller", "thrillers", "suspense"},
            {"Policier", "policier", "policiers", "crime", "polar", "mystere", "mystery"},
            {"Horreur", "horreur", "horror", "epouvante"},
            {"Science-fiction", "science fiction", "sci fi", "scifi", "sf"},
            {"Fantastique", "fantastique", "fantasy", "fantaisie"},
            {"Animation", "animation", "anime", "animes", "manga", "mangas", "dessins animes"},
            {"Famille", "famille", "familial", "family", "enfant", "enfants", "jeunesse", "kids"},
            {"Romance", "romance", "romantique", "amour"},
            {"Documentaire", "documentaire", "documentaires", "documentary", "docu", "docs"},
            {"Histoire", "histoire", "historique", "history"}, {"Guerre", "guerre", "war"}, {"Western", "western", "westerns"},
            {"Musique", "musique", "musical", "music"}, {"Biographie", "biographie", "biopic", "biography"},
            {"Spectacle", "spectacle", "spectacles", "theatre", "stand up"}, {"Noël", "noel", "christmas"},
            {"Arts martiaux", "arts martiaux", "martial"},
    };

    /** The genres said by a text: a title's own ("Action, Aventure") or its group's name ("VOD | Comédie"). */
    static List<String> genres(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String f = " " + Names.fold(text) + " ";
        for (String[] g : GENRES) {
            for (int i = 1; i < g.length; i++) {
                if (f.contains(" " + g[i] + " ")) {
                    out.add(g[0]);
                    break;
                }
            }
        }
        return out;
    }

    /**
     * Tells titles' genres. Many panels give none in the list of films: the group's name then says it, when it can.
     * Each text is read once, however many titles share it. Not for two threads at once.
     */
    static final class Genres {
        private final Map<String, String> groupNames;
        private final Map<String, List<String>> read = new HashMap<>();

        /** groupNames: each group's name, by id. */
        Genres(Map<String, String> groupNames) {
            this.groupNames = groupNames;
        }

        List<String> of(Item i) {
            List<String> own = i.genre.isEmpty() ? Collections.emptyList() : read.computeIfAbsent(i.genre, Hub::genres);
            if (!own.isEmpty()) return own;
            String group = groupNames.get(i.categoryId);
            return group == null ? own : read.computeIfAbsent(group, Hub::genres);
        }
    }

    /** The genres there are titles of, the fullest first. */
    static List<Tile> genres(List<Item> items, Genres genres) {
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String[] g : GENRES) n.put(g[0], 0);
        for (Item i : items) for (String g : genres.of(i)) n.merge(g, 1, Integer::sum);
        List<Tile> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : n.entrySet()) {
            if (e.getValue() >= TILE_MIN) out.add(new Tile(e.getKey(), e.getValue()));
        }
        out.sort((a, b) -> Integer.compare(b.count, a.count));
        return out.size() > TILES ? new ArrayList<>(out.subList(0, TILES)) : out.size() < 2 ? new ArrayList<>() : out;
    }

    /** Colours for the tiles, one after the other: neighbours never look alike. Livelier than behind a title. */
    static int[] colours(int position) {
        int[] pair = Tint.PAIRS[Math.floorMod(position, Tint.PAIRS.length)];
        return new int[]{lighter(pair[0]), pair[0]};
    }

    private static int lighter(int colour) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) out |= Math.min(0xFF, (colour >> shift & 0xFF) * 3 / 2) << shift;
        return out;
    }

    // ---- several sections together ----

    /** Films and series together, best rated first, for Accueil's top 10. */
    static List<Item> top(List<Item> films, List<Item> series) {
        List<Item> both = new ArrayList<>(newest(films, TOP_FROM));
        both.addAll(newest(series, TOP_FROM));
        List<Item> l = best(both, TOP);
        return l.size() < TOP ? new ArrayList<>() : l;
    }
}
