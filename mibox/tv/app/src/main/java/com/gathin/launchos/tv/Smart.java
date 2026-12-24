package com.gathin.launchos.tv;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.regex.Pattern;

/**
 * Smart sorting, from the names alone (nothing is sent anywhere): what a group is about, which country it is for,
 * groups for adults, the French TNT numbers of channels, and the same channel offered in several qualities.
 */
final class Smart {
    /** What a group is about, in the order smart sorting shows them. */
    enum Theme { GENERAL, NEWS, SPORT, MOVIES, SERIES, KIDS, DOCS, ENTERTAINMENT, MUSIC, REGIONAL, OTHER, ADULT }

    /** How groups are put in order. */
    enum GroupOrder { SMART, AZ, PANEL }

    /** How the channels of a group are put in order. */
    enum ChannelOrder { TNT, PANEL, AZ }

    static final String HOME = "fr";

    private static final Pattern ADULT = Pattern.compile(
            "(?i)(?:\\bxxx\\b|\\badult[eo]?s?\\b(?!\\s+swim)|\\bporn\\w*|\\+\\s?18\\b|\\b18\\s?\\+|(?<!\\w)-18\\b"
                    + "|\\bcharme\\b|[eéÉ]roti(?:que|c)|\\bdorcel\\b|\\bplayboy\\b|\\bbrazzers\\b|\\bhustler\\b|\\bhentai\\b)");

    /** Words (folded) that tell the theme; the first theme with a word in the name wins, in this order. */
    private static final Object[][] THEMES = {
            {Theme.KIDS, "enfant", "enfants", "jeunesse", "kids", "kid", "junior", "juniors", "cartoon", "cartoons",
                    "dessin", "dessins", "disney", "gulli", "toons", "nickelodeon", "nick", "piwi", "tiji", "boomerang"},
            {Theme.SPORT, "sport", "sports", "foot", "football", "soccer", "ligue", "rugby", "tennis", "f1", "formule",
                    "formula", "nba", "nfl", "nhl", "ufc", "boxe", "boxing", "bein", "eurosport", "golf", "cyclisme",
                    "moto", "motogp", "handball", "basket", "dazn", "equipe", "match", "matchs"},
            {Theme.NEWS, "info", "infos", "information", "informations", "news", "actualite", "actualites", "journal",
                    "bfm", "bfmtv", "cnews", "lci", "franceinfo", "euronews"},
            {Theme.DOCS, "doc", "docs", "documentaire", "documentaires", "documentary", "decouverte", "decouvertes",
                    "nature", "histoire", "history", "science", "sciences", "geographic", "animaux", "planete",
                    "ushuaia", "discovery"},
            {Theme.MUSIC, "musique", "musiques", "music", "clip", "clips", "radio", "radios", "mtv", "mezzo", "concert",
                    "concerts"},
            {Theme.MOVIES, "cinema", "cine", "film", "films", "movie", "movies", "ocs", "box office"},
            {Theme.SERIES, "serie", "series", "show", "shows", "feuilleton", "feuilletons"},
            {Theme.REGIONAL, "region", "regions", "regional", "regionales", "local", "locales", "locale"},
            {Theme.ENTERTAINMENT, "divertissement", "divertissements", "variete", "varietes", "entertainment",
                    "telerealite", "realite", "culture", "lifestyle", "cuisine", "jeux", "humour"},
            {Theme.GENERAL, "generaliste", "generalistes", "tnt", "nationale", "nationales", "principales",
                    "principal", "general", "generales", "hertzien"},
    };

    /** Country words at the start of a panel's group name, folded, and the code they stand for. */
    private static final Map<String, String> COUNTRIES = new HashMap<>();
    /** Countries close to home for a French household: after home, before the rest. */
    private static final List<String> NEAR = java.util.Arrays.asList("be", "ch", "ca", "lu", "mc");

    static {
        String[][] c = {
                {"fr", "fr", "france", "french", "francais", "vf", "vff"},
                {"be", "be", "belgique", "belgium", "belge"},
                {"ch", "ch", "suisse", "swiss"},
                {"ca", "ca", "qc", "quebec", "canada"},
                {"lu", "lu", "luxembourg"},
                {"mc", "mc", "monaco"},
                {"uk", "uk", "gb", "england", "british"},
                {"us", "us", "usa", "america"},
                {"de", "de", "ger", "germany", "deutschland", "allemagne"},
                {"it", "it", "ita", "italia", "italie", "italy"},
                {"es", "es", "esp", "espana", "espagne", "spain"},
                {"pt", "pt", "portugal"},
                {"nl", "nl", "netherlands", "pays bas"},
                {"ar", "ar", "arab", "arabic", "arabe"},
                {"tr", "tr", "turk", "turkey", "turquie"},
                {"ma", "maroc", "morocco"},
                {"dz", "dz", "algerie", "algeria"},
                {"tn", "tn", "tunisie", "tunisia"},
                {"af", "af", "afrique", "africa"},
                {"pl", "pl", "polska", "pologne"},
                {"ro", "ro", "romania", "roumanie"},
                {"in", "india", "inde"},
                {"exyu", "exyu", "ex yu"},
        };
        for (String[] row : c) for (int i = 1; i < row.length; i++) COUNTRIES.put(row[i], row[0]);
    }

    /**
     * The national TNT channels and their numbers, by folded name: Arcom's list, 1 to 26, as renumbered on 6 June
     * 2025 (Chérie 25 became RMC Life on 1 October 2025; Paris Première, 26, is the one pay channel). Former names
     * are kept for panels that have not followed.
     */
    private static final Map<String, Integer> TNT = new HashMap<>();
    /** Well-known general channels that have no TNT number any more: Généralistes, without a number. */
    private static final java.util.Set<String> GENERAL = new java.util.HashSet<>(java.util.Arrays.asList(
            "canal", "canal plus", "canalplus", "c8", "nrj 12", "nrj12"));

    static {
        Object[][] t = {
                {1, "tf1", "tf 1"}, {2, "france 2", "france2"}, {3, "france 3", "france3"},
                {4, "france 4", "france4"}, {5, "france 5", "france5"}, {6, "m6", "m 6"}, {7, "arte", "arte fr"},
                {8, "lcp", "lcp an", "lcp assemblee nationale", "la chaine parlementaire", "public senat",
                        "lcp public senat", "lcp an public senat", "lcp assemblee nationale public senat"},
                {9, "w9", "w 9"}, {10, "tmc"}, {11, "tfx"}, {12, "gulli"}, {13, "bfm tv", "bfmtv", "bfm"},
                {14, "cnews", "c news"}, {15, "lci"}, {16, "franceinfo", "france info", "franceinfo tv", "france info tv"},
                {17, "cstar", "c star"}, {18, "t18", "t 18", "cmi tv"}, {19, "novo19", "novo 19", "oftv"},
                {20, "tf1 series films", "tf1 series", "tf1 series film"}, {21, "l equipe", "lequipe", "equipe",
                        "la chaine l equipe", "l equipe tv", "l equipe 21"},
                {22, "6ter", "6 ter"}, {23, "rmc story"}, {24, "rmc decouverte"},
                {25, "rmc life", "cherie 25", "cherie25"}, {26, "paris premiere"},
        };
        for (Object[] row : t) for (int i = 1; i < row.length; i++) TNT.put((String) row[i], (Integer) row[0]);
    }

    private Smart() {
    }

    /** Whether a group or channel name is for adults: kept out of sight in smart mode. */
    static boolean adult(String raw) {
        return raw != null && ADULT.matcher(raw).find();
    }

    static Theme theme(String raw) {
        if (adult(raw)) return Theme.ADULT;
        String f = " " + Names.fold(raw) + " ";
        for (Object[] row : THEMES) {
            for (int i = 1; i < row.length; i++) {
                if (f.contains(" " + row[i] + " ")) return (Theme) row[0];
            }
        }
        return Theme.OTHER;
    }

    /** The country a panel's group is for ("fr", "uk"…), from its first word; "" when it says none. */
    static String country(String raw) {
        String f = Names.fold(raw);
        if (f.isEmpty()) return "";
        String[] w = f.split(" ");
        // Panels often put a word before the country: "VIP FR | …", "4K FRANCE", "EU | FR …". Up to two of those go.
        int s = 0;
        while (s < 2 && s < w.length - 1 && NOISE.contains(w[s])) s++;
        String one = COUNTRIES.get(w[s]);
        if (one != null && (w.length > s + 1 || !w[s].equals("ca"))) return one;
        if (w.length > s + 1) {
            String two = COUNTRIES.get(w[s] + " " + w[s + 1]);
            if (two != null) return two;
        }
        return "";
    }

    /** Words panels put in front of a group's country, which say nothing about it. */
    private static final java.util.Set<String> NOISE = new java.util.HashSet<>(java.util.Arrays.asList(
            "vip", "premium", "eu", "europe", "4k", "uhd", "fhd", "hd", "sd", "hevc", "tv", "iptv", "live", "top", "new",
            "chaines", "chaine", "channels", "canaux"));

    /** 0 for home, 1 when no country is said, 2 for countries close to home, 3 for the rest. */
    static int countryRank(String raw) {
        String c = country(raw);
        if (c.equals(HOME)) return 0;
        if (c.isEmpty()) return 1;
        return NEAR.contains(c) ? 2 : 3;
    }

    /**
     * Groups in order. Pinned groups come first, in the order they were pinned, whatever the mode. Smart: home
     * country first, then the countries close to it, then the rest; inside each, by theme (general, news, sport,
     * films…), then A to Z. AZ: A to Z. PANEL: as the panel sends them.
     */
    static List<Xtream.Category> orderGroups(List<Xtream.Category> cats, GroupOrder mode,
                                             Function<Xtream.Category, String> shown, ToLongFunction<Xtream.Category> pinnedAt) {
        List<Xtream.Category> out = new ArrayList<>(cats);
        Map<Xtream.Category, Integer> panel = new HashMap<>();
        Map<Xtream.Category, String> keys = new HashMap<>();
        for (int i = 0; i < out.size(); i++) {
            Xtream.Category c = out.get(i);
            panel.put(c, i);
            keys.put(c, Names.groupKey(shown.apply(c)));
        }
        out.sort((a, b) -> {
            long pa = pinnedAt.applyAsLong(a), pb = pinnedAt.applyAsLong(b);
            if ((pa > 0) != (pb > 0)) return pa > 0 ? -1 : 1;
            if (pa > 0) return Long.compare(pa, pb);
            if (mode == GroupOrder.PANEL) return Integer.compare(panel.get(a), panel.get(b));
            if (mode == GroupOrder.SMART) {
                int r = Integer.compare(countryRank(a.name), countryRank(b.name));
                if (r != 0) return r;
                r = theme(a.name).compareTo(theme(b.name));
                if (r != 0) return r;
            }
            int k = keys.get(a).compareTo(keys.get(b));
            return k != 0 ? k : shown.apply(a).compareTo(shown.apply(b));
        });
        return out;
    }

    /** The channel's French TNT number, or 0. */
    static int tnt(String title) {
        return tntFolded(Names.fold(title));
    }

    /** Same, from a name already folded (an item's key): no work per channel on long lists. */
    static int tntFolded(String f) {
        Integer n = TNT.get(f);
        if (n != null) return n;
        if (f.startsWith("france 3 ")) return 3;   // France 3's regional editions
        return 0;
    }

    /** A general channel by its folded name: on the TNT, or one of those that left it. */
    static boolean general(String f) {
        return tntFolded(f) > 0 || GENERAL.contains(f);
    }

    /** Lower is better: the quality kept when the same channel comes several times. Full HD first, it is steady. */
    static int qualityRank(String tag) {
        switch (tag == null ? "" : tag.toUpperCase(Locale.ROOT)) {
            case "FHD":
            case "1080P":
                return 0;
            case "HD":
            case "720P":
                return 1;
            case "":
                return 2;
            case "4K":
            case "UHD":
                return 3;
            case "HEVC":
            case "H265":
                return 4;
            case "SD":
                return 5;
            default:
                return 2;
        }
    }

    /** One entry per channel name: the best quality is kept, at the place of the first one. */
    static List<Item> dedupe(List<Item> items) {
        return dedupe(items, null);
    }

    /** The same; versionsOut (when given) receives every version of each kept channel, best first, by its id. */
    static List<Item> dedupe(List<Item> items, Map<String, List<Item>> versionsOut) {
        LinkedHashMap<String, List<Item>> byName = new LinkedHashMap<>();
        for (Item i : items) byName.computeIfAbsent(i.key.isEmpty() ? "id:" + i.id : i.key, k -> new ArrayList<>()).add(i);
        List<Item> out = new ArrayList<>(byName.size());
        for (List<Item> versions : byName.values()) {
            List<Item> sorted = new ArrayList<>(versions);
            sorted.sort((a, b) -> Integer.compare(qualityRank(a.tag), qualityRank(b.tag)));   // stable: ties keep order
            Item main = sorted.get(0);
            out.add(main);
            if (versionsOut != null && sorted.size() > 1) versionsOut.put(main.id, sorted);
        }
        return out;
    }

    /**
     * Channels in order, without their doubles when asked. TNT: the French TNT channels by their number, then every
     * other channel by the panel's channel number, lowest first, and those without a number A to Z. PANEL: by the
     * panel's channel number, lowest first (panels that list them newest first come out right), those without a
     * number in the panel's order after them. AZ: A to Z.
     */
    static List<Item> arrange(List<Item> items, ChannelOrder mode, boolean dedupe) {
        return arrange(items, mode, dedupe, null);
    }

    /**
     * The same; with dedupe, versionsOut (when given) receives every version of each channel kept, best first, by
     * the kept one's id, so the screen can offer the other qualities on a long press.
     */
    static List<Item> arrange(List<Item> items, ChannelOrder mode, boolean dedupe, Map<String, List<Item>> versionsOut) {
        List<Item> out = dedupe ? dedupe(items, versionsOut) : new ArrayList<>(items);
        if (mode == ChannelOrder.AZ) {
            out.sort((a, b) -> {
                int k = a.key.compareTo(b.key);
                return k != 0 ? k : Integer.compare(qualityRank(a.tag), qualityRank(b.tag));
            });
            return out;
        }
        Map<Item, Integer> tnt = new HashMap<>();
        for (Item i : out) tnt.put(i, mode == ChannelOrder.TNT ? tntFolded(i.key) : 0);
        out.sort((a, b) -> {
            int ta = tnt.get(a), tb = tnt.get(b);
            if ((ta > 0) != (tb > 0)) return ta > 0 ? -1 : 1;
            if (ta != tb) return Integer.compare(ta, tb);
            int n = byNumber(a, b);
            if (n != 0 || mode == ChannelOrder.PANEL) return n;
            return a.key.compareTo(b.key);   // TNT: channels without a number A to Z, as before
        });
        return out;
    }

    /** The panel's channel number, lowest first; a channel without one after those that have one, in its place. */
    static int byNumber(Item a, Item b) {
        if ((a.num > 0) != (b.num > 0)) return a.num > 0 ? -1 : 1;
        return Integer.compare(a.num, b.num);
    }

    /** "Action, Aventure" as "Action": a title's first genre, trimmed (empty when there is none). */
    static String firstGenre(String genre) {
        if (genre == null) return "";
        String[] parts = genre.split("[,/|]");
        if (parts.length == 0) return "";
        String g = parts[0].trim();
        return g.length() < 2 ? "" : Character.toUpperCase(g.charAt(0)) + g.substring(1);
    }
}
