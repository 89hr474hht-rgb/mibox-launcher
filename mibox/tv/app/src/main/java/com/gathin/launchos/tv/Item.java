package com.gathin.launchos.tv;

/** One thing the lists show: a live channel, a film, a series or an episode. Immutable; built by the factories below. */
final class Item {
    enum Kind { LIVE, MOVIE, SERIES, EPISODE }

    final Kind kind;
    final String id;
    /** The name as the panel sent it. */
    final String name;
    final String image;
    /** The file extension the panel gives for films and episodes (mp4, mkv…); empty for channels and series. */
    final String ext;
    final int num;
    final String plot;
    final String categoryId;
    /** When the panel added it (seconds since 1970), 0 when unknown. Series: when it last changed. */
    final long added;
    /** Out of 10, 0 when unknown. */
    final float rating;
    final String genre;
    /** A wide picture (series only, from the list), "" when none. */
    final String backdrop;
    /** Length of a film or an episode, 0 when unknown. */
    final int seconds;

    /** The name to show, its quality tag and year (taken from the name, or from the panel's date). */
    final String title;
    final String tag;
    final int year;
    /** For sorting and search: folded title. */
    final String key;

    /** Channels: how many days back the provider keeps the programmes ("Depuis le début"), 0 when it does not. */
    final int archiveDays;

    /** For adults, as the panel marks it, or as a channel's own name says. Its group is judged apart ({@link Access}). */
    final boolean adult;

    /** A channel, from what is remembered about it (favourites, hidden channels, history). */
    static Item live(String id, String name, String image, int num, String categoryId) {
        return live(id, name, image, num, categoryId, false);
    }

    static Item live(String id, String name, String image, int num, String categoryId, boolean adult) {
        return new Item(Kind.LIVE, id, name, image, "", num, "", categoryId, 0, 0f, "", "", 0, 0, adult);
    }

    /** A film known only by what was passed along (an Intent, Reprendre). */
    static Item movie(String id, String name, String image, String ext, String categoryId, boolean adult) {
        return new Item(Kind.MOVIE, id, name, image, ext, 0, "", categoryId, 0, 0f, "", "", 0, 0, adult);
    }

    /** A series known only by its name and cover; added is when it last changed (or was watched), in seconds. */
    static Item series(String id, String name, String image, long added, String categoryId, boolean adult) {
        return new Item(Kind.SERIES, id, name, image, "", 0, "", categoryId, added, 0f, "", "", 0, 0, adult);
    }

    /** An episode of a season (get_series_info, or passed to the player). Its group is its series', kept by them. */
    static Item episode(String id, String name, String image, String ext, int num, String plot, int seconds) {
        return new Item(Kind.EPISODE, id, name, image, ext, num, plot, "", 0, 0f, "", "", 0, seconds, false);
    }

    /** An item of a section's list as the panel sends it (Xtream.readItems). */
    static Item listed(Kind kind, String id, String name, String image, String ext, int num, String plot,
                       String categoryId, long added, float rating, String genre, String backdrop, int releaseYear,
                       boolean adult) {
        return listed(kind, id, name, image, ext, num, plot, categoryId, added, rating, genre, backdrop, releaseYear,
                adult, 0);
    }

    /** The same, with the days of programmes the provider keeps for a channel. */
    static Item listed(Kind kind, String id, String name, String image, String ext, int num, String plot,
                       String categoryId, long added, float rating, String genre, String backdrop, int releaseYear,
                       boolean adult, int archiveDays) {
        return new Item(kind, id, name, image, ext, num, plot, categoryId, added, rating, genre, backdrop, releaseYear, 0,
                adult, archiveDays, null, null);
    }

    /**
     * An item read back from the box ({@link CatalogueDb}): its name was cleaned when the panel sent it, which is most
     * of the work on a long list. adult is the final answer, the channel's own name included.
     */
    static Item stored(Kind kind, String id, String name, String image, String ext, int num, String plot,
                       String categoryId, long added, float rating, String genre, String backdrop, boolean adult,
                       int archiveDays, String title, String tag, int year, String key) {
        return new Item(kind, id, name, image, ext, num, plot, categoryId, added, rating, genre, backdrop, 0, 0, adult,
                archiveDays, new Names.Clean(title, tag, year), key);
    }

    /** Whether the two would look and play the same: a refresh that brought nothing new changes no screen. */
    boolean same(Item o) {
        return kind == o.kind && num == o.num && added == o.added && year == o.year && adult == o.adult
                && archiveDays == o.archiveDays && Float.compare(rating, o.rating) == 0 && id.equals(o.id)
                && name.equals(o.name) && image.equals(o.image) && ext.equals(o.ext) && plot.equals(o.plot)
                && categoryId.equals(o.categoryId) && genre.equals(o.genre) && backdrop.equals(o.backdrop);
    }

    private Item(Kind kind, String id, String name, String image, String ext, int num, String plot, String categoryId,
                 long added, float rating, String genre, String backdrop, int releaseYear, int seconds, boolean adult) {
        this(kind, id, name, image, ext, num, plot, categoryId, added, rating, genre, backdrop, releaseYear, seconds,
                adult, 0, null, null);
    }

    /** clean and key are null for a name to work out here. */
    private Item(Kind kind, String id, String name, String image, String ext, int num, String plot, String categoryId,
                 long added, float rating, String genre, String backdrop, int releaseYear, int seconds, boolean adult,
                 int archiveDays, Names.Clean clean, String key) {
        // A film may well be called "xXx": only a channel is judged by its own name.
        this.adult = adult || clean == null && kind == Kind.LIVE && Smart.adult(name);
        this.archiveDays = archiveDays;
        this.kind = kind;
        this.id = id;
        this.name = name;
        this.image = image;
        this.ext = ext;
        this.num = num;
        this.plot = plot;
        this.categoryId = categoryId;
        this.added = added;
        this.rating = rating;
        this.genre = genre;
        this.backdrop = backdrop;
        this.seconds = seconds;
        Names.Clean c = clean != null ? clean : Names.clean(name);
        this.title = c.title;
        this.tag = c.tag;
        this.year = c.year != 0 ? c.year : releaseYear;
        this.key = key != null ? key : Names.sortKey(c.title);
    }
}
