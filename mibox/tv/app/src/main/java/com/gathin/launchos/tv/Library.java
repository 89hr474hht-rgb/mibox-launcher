package com.gathin.launchos.tv;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One section's catalogue (channels, films or series), kept for the whole app: the categories, then every item
 * at once, read as it arrives, so the home pages can show the newest films, rows by group and search across
 * everything. A panel that refuses the whole list is read one category at a time instead ({@link #partial}).
 * The lists are read again once they are {@link #MAX_AGE_MS} old (or what Réglages chose, {@link #keepHours}), or when
 * asked ({@link #refresh}). They are also kept on the box ({@link CatalogueDb}): when the app opens, what was there last
 * time shows at once, whatever the server does, and is read again behind when it is {@link #COLD_AGE_MS} old. What was there stays on screen meanwhile, and is replaced in one go only by a complete
 * new list: a failed refresh changes nothing. Screens take what they show from {@link Access}, not from here. Main
 * thread only; the whole list is read on {@link Bg#sync}, a single category on {@link Bg#run}.
 */
final class Library {
    static final long MAX_AGE_MS = 6 * 60 * 60 * 1000L;
    /** How long the lists are kept, as chosen in Réglages › Données (6 h unless chosen). */
    private static long maxAgeMs = MAX_AGE_MS;
    /** How many of the newest items the home page and its hero use. */
    private static final int RECENT = 60;
    /** After a refresh that failed, how long the older lists are shown before one is tried again by itself. */
    private static final long RETRY_MS = 5 * 60 * 1000L;

    /** Lists read back from the box when the app opens are read again behind from this age on. */
    static final long COLD_AGE_MS = 30 * 60 * 1000L;

    /** How a refresh ended. */
    interface Outcome {
        /** error is null when the lists were replaced, or when the refresh was dropped (superseded: another account). */
        void ended(boolean replaced, XtreamException error, boolean superseded);
    }

    private static final Map<Xtream.Section, Library> ALL = new HashMap<>();
    private static int accountVersion = -1;
    private static int generation;
    /** Where the lists are kept between two openings; null in the JVM tests. */
    private static CatalogueDb disk;
    /** Told when lists on screen were replaced by newer ones. */
    private static Runnable replaced;

    final Xtream.Section section;
    private List<Xtream.Category> categories;
    private List<Xtream.Category> prefixFor;
    private String prefix;
    private List<Item> items;
    private Map<String, List<Item>> byCategory = new HashMap<>();
    private Map<String, Item> byId = new HashMap<>();
    private List<Item> recent = Collections.emptyList();
    private boolean partial;
    private XtreamException error;
    private long loadedAt, failedAt;
    private boolean loading;
    /** The box was asked for what it kept, for this account. */
    private boolean diskAsked;
    /** These lists come from the box and the server was not asked since. */
    private boolean cold;
    /** Told how much of the list being read has arrived; written here, read by the download thread. */
    private volatile Http.Progress progress;
    private int epoch;
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<Outcome> outcomes = new ArrayList<>();
    private final Map<String, List<Runnable>> categoryWaiting = new HashMap<>();

    private Library(Xtream.Section section) {
        this.section = section;
    }

    static Library of(Xtream.Section s) {
        Library l = ALL.get(s);
        if (l == null) {
            l = new Library(s);
            ALL.put(s, l);
        }
        return l;
    }

    /** Keeps the lists on the box between two openings. */
    static void keepOnDisk(android.content.Context c) {
        disk = CatalogueDb.get(c);
    }

    /** One listener, for the main screen: the lists it shows were replaced by newer ones (null to stop). */
    static void onReplaced(Runnable r) {
        replaced = r;
    }

    /** Forgets everything when the account changed since the last call. */
    static void forAccount(int version) {
        if (version == accountVersion) return;
        accountVersion = version;
        for (Library l : ALL.values()) l.forgetQuietly();
        generation++;
    }

    /** Changes whenever something is dropped or replaced, so a screen knows to show it again. */
    static int generation() {
        return generation;
    }

    // ---- state ----

    /** The lists are there and nothing needs doing: recent enough, being read again, or just tried in vain. */
    boolean ready() {
        return categories != null && (fresh() || loading || since(failedAt) < RETRY_MS);
    }

    boolean loading() {
        return loading;
    }

    /** The last failure, when nothing could be read (null when older lists are still there). */
    XtreamException error() {
        return error;
    }

    /** The prefix most of this section's groups share, taken off their names (null when none). */
    String groupPrefix() {
        List<Xtream.Category> cats = categories;
        if (cats == null) return null;
        if (prefixFor != cats) {
            List<String> names = new java.util.ArrayList<>();
            for (Xtream.Category c : cats) names.add(c.name);
            prefix = Names.groupPrefix(names);
            prefixFor = cats;
        }
        return prefix;
    }

    /** The panel's categories in its own order (null before the first load). */
    List<Xtream.Category> categories() {
        return categories;
    }

    /** Every item, or null when only some categories could be read. */
    List<Item> all() {
        return items;
    }

    boolean partial() {
        return partial;
    }

    /** A category's items in the panel's order, or null when not read yet. */
    List<Item> items(String categoryId) {
        return byCategory.get(categoryId);
    }

    /** The groups the items say they are in, whether or not the panel lists them. */
    java.util.Set<String> groupIds() {
        return byCategory.keySet();
    }

    Item find(String id) {
        return byId.get(id);
    }

    /** The newest items, newest first (from every category read so far). */
    List<Item> recent() {
        return recent;
    }

    long loadedAt() {
        return loadedAt;
    }

    // ---- loading ----

    /**
     * Calls done on the main thread once the section can be shown (or failed): at once when lists are there, even old
     * ones, which are then read again behind.
     */
    void load(Xtream api, Runnable done) {
        if (ready()) {
            done.run();
            return;
        }
        if (categories != null) {
            if (api != null) read(api);
            done.run();
            return;
        }
        waiting.add(done);
        if (loading) return;
        if (api == null) flush();
        else if (disk != null && !diskAsked) readKept(api);
        else read(api);
    }

    /** What the box kept, shown at once; then the server, behind, unless it was read a moment ago. */
    private void readKept(Xtream api) {
        diskAsked = true;
        loading = true;
        int e = epoch;
        CatalogueDb db = disk;
        String account = api.accountKey();
        Bg.disk(() -> {
            CatalogueDb.Kept k = db.read(account, section);
            return k == null || k.categories.isEmpty() && k.items.isEmpty() ? null
                    : new Object[]{k.categories, k.items, index(k.items), k.readAt};
        }, (result, failure) -> {
            if (e != epoch) return;
            loading = false;
            if (result != null && categories == null) {
                @SuppressWarnings("unchecked") List<Xtream.Category> cats = (List<Xtream.Category>) result[0];
                @SuppressWarnings("unchecked") List<Item> list = (List<Item>) result[1];
                put(cats, list, (Index) result[2], (Long) result[3]);
                cold = true;
            }
            // Asked for meanwhile (Actualiser), nothing kept, or kept for too long: the server.
            if (categories == null || !outcomes.isEmpty() || !ready()) read(api);
            if (categories != null) flush();
        });
    }

    /**
     * Reads the section again whatever its age, joining a read already under way. The lists on screen are replaced
     * when the new ones are complete, and kept when they are not.
     */
    void refresh(Xtream api, Http.Progress progress, Outcome outcome) {
        this.progress = progress;
        outcomes.add(outcome);
        if (!loading) read(api);   // while the box is being read, readKept goes on to the server
    }

    private void read(Xtream api) {
        loading = true;
        int e = epoch;
        Xtream.Section s = section;
        // The whole catalogue: on the catalogue thread, so screens keep their own pool.
        Bg.sync(() -> {
            List<Xtream.Category> cats = api.categories(s);
            List<Item> list = null;
            XtreamException refused = null;
            try {
                list = api.items(s, null, (read, total) -> {
                    Http.Progress p = progress;
                    if (p != null) p.bytes(read, total);
                });
            } catch (XtreamException failed) {
                // Too big, or a panel that wants a category: read the categories one by one when they are shown.
                refused = failed;
            }
            return new Object[]{cats, list, list == null ? null : index(list), refused};
        }, (result, failure) -> {
            if (e != epoch) return;
            loading = false;
            progress = null;
            XtreamException failed = failure;
            if (failed == null) {
                @SuppressWarnings("unchecked") List<Xtream.Category> cats = (List<Xtream.Category>) result[0];
                @SuppressWarnings("unchecked") List<Item> list = (List<Item>) result[1];
                if (keepOld(size(categories), size(items), cats.size(), list == null ? -1 : list.size())) {
                    failed = result[3] != null ? (XtreamException) result[3]
                            : new XtreamException(XtreamException.Kind.BAD_ANSWER, 0);
                } else {
                    replace(api, cats, list, (Index) result[2]);
                }
            }
            if (failed != null) {
                failedAt = System.currentTimeMillis();
                error = categories == null ? failed : null;
            }
            flush();
            ended(failed == null, failed, false);
        });
    }

    private static int size(List<?> l) {
        return l == null ? -1 : l.size();
    }

    /**
     * Whether an answer is to be dropped in favour of the lists already there: nothing at all where there was
     * something, or categories without the whole list that could be read before. Sizes, -1 for a list that is not
     * there. Pure, tested on the JVM.
     */
    static boolean keepOld(int oldCategories, int oldItems, int newCategories, int newItems) {
        if (oldCategories > 0 && newCategories <= 0) return true;
        return oldItems > 0 && newItems <= 0;
    }

    private void replace(Xtream api, List<Xtream.Category> cats, List<Item> list, Index index) {
        long now = System.currentTimeMillis();
        CatalogueDb db = disk;
        if (list != null && categories != null && sameLists(categories, items, cats, list)) {
            // The same lists again: nothing to show again, nothing to write again.
            error = null;
            failedAt = 0;
            loadedAt = now;
            cold = false;
            if (db != null) keep(() -> db.touch(api.accountKey(), section, now));
            return;
        }
        boolean shown = categories != null;
        put(cats, list, index, now);
        cold = false;
        if (db != null && list != null) keep(() -> db.write(api.account(), section, cats, list, now));
        if (shown) {
            generation++;
            // After this read is over, so the screen finds the section ready.
            if (replaced != null) Bg.MAIN.post(() -> {
                if (replaced != null) replaced.run();
            });
        }
    }

    private static void keep(Runnable write) {
        Bg.disk(() -> {
            write.run();
            return Boolean.TRUE;
        }, (done, failed) -> {
        });
    }

    /** Whether an answer holds exactly what was there. Pure, tested on the JVM. */
    static boolean sameLists(List<Xtream.Category> oldCats, List<Item> old, List<Xtream.Category> cats, List<Item> list) {
        if (old == null || list == null || oldCats.size() != cats.size() || old.size() != list.size()) return false;
        for (int i = 0; i < cats.size(); i++) {
            if (!cats.get(i).id.equals(oldCats.get(i).id) || !cats.get(i).name.equals(oldCats.get(i).name)) return false;
        }
        for (int i = 0; i < list.size(); i++) if (!list.get(i).same(old.get(i))) return false;
        return true;
    }

    private void put(List<Xtream.Category> cats, List<Item> list, Index index, long readAt) {
        error = null;
        failedAt = 0;
        categories = cats;
        loadedAt = readAt;
        items = list;
        partial = list == null;
        byCategory = partial ? new HashMap<>() : index.byCategory;
        byId = partial ? new HashMap<>() : index.byId;
        recent = partial ? Collections.emptyList() : index.recent;
    }

    /** When the whole list could not be read: reads one category, then calls done (main thread). */
    void loadCategory(Xtream api, String categoryId, Runnable done) {
        if (!partial || byCategory.containsKey(categoryId) || api == null) {
            done.run();
            return;
        }
        List<Runnable> w = categoryWaiting.get(categoryId);
        if (w != null) {
            w.add(done);
            return;
        }
        w = new ArrayList<>();
        w.add(done);
        categoryWaiting.put(categoryId, w);
        int e = epoch;
        Xtream.Section s = section;
        // One category, for a row on screen: interactive work, not a catalogue download.
        Bg.run(() -> api.items(s, categoryId), (list, failure) -> {
            if (e != epoch) return;
            // Read against lists replaced in the meantime: still that category's items.
            List<Runnable> all = categoryWaiting.remove(categoryId);
            if (list != null) {
                byCategory.put(categoryId, list);
                for (Item i : list) byId.put(i.id, i);
                List<Item> merged = new ArrayList<>(recent);
                merged.addAll(list);
                recent = newest(merged);
            }
            if (all != null) for (Runnable r : all) r.run();
        });
    }

    private void forgetQuietly() {
        epoch++;
        categories = null;
        items = null;
        byCategory = new HashMap<>();
        byId = new HashMap<>();
        recent = Collections.emptyList();
        partial = false;
        error = null;
        loadedAt = 0;
        failedAt = 0;
        loading = false;
        diskAsked = false;
        cold = false;
        progress = null;
        categoryWaiting.clear();
        flush();
        ended(false, null, true);
    }

    private void ended(boolean replaced, XtreamException failed, boolean superseded) {
        List<Outcome> all = new ArrayList<>(outcomes);
        outcomes.clear();
        for (Outcome o : all) o.ended(replaced, failed, superseded);
    }

    private void flush() {
        List<Runnable> all = new ArrayList<>(waiting);
        waiting.clear();
        for (Runnable r : all) r.run();
    }

    /** Main thread. The lists are read again by themselves once they are that many hours old. */
    static void keepHours(int hours) {
        maxAgeMs = Math.max(1, hours) * 60 * 60 * 1000L;
    }

    /** Groups without a single item are more likely a panel in trouble than its list: not kept for hours. */
    private boolean fresh() {
        boolean hollow = items != null && items.isEmpty() && !categories.isEmpty();
        return since(loadedAt) < (hollow ? RETRY_MS : cold ? Math.min(COLD_AGE_MS, maxAgeMs) : maxAgeMs);
    }

    /** Time gone since then; a clock set back counts as long ago. */
    private static long since(long at) {
        long age = System.currentTimeMillis() - at;
        return age >= 0 ? age : Long.MAX_VALUE;
    }

    // ---- indexing (background thread) ----

    private static final class Index {
        final Map<String, List<Item>> byCategory = new LinkedHashMap<>();
        final Map<String, Item> byId = new HashMap<>();
        List<Item> recent;
    }

    private static Index index(List<Item> list) {
        Index x = new Index();
        for (Item i : list) {
            List<Item> c = x.byCategory.get(i.categoryId);
            if (c == null) {
                c = new ArrayList<>();
                x.byCategory.put(i.categoryId, c);
            }
            c.add(i);
            x.byId.put(i.id, i);
        }
        x.recent = newest(list);
        return x;
    }

    /** The newest items, newest first; items without a date are left out. */
    static List<Item> newest(List<Item> list) {
        List<Item> dated = new ArrayList<>();
        for (Item i : list) if (i.added > 0) dated.add(i);
        dated.sort((a, b) -> Long.compare(b.added, a.added));
        return new ArrayList<>(dated.subList(0, Math.min(RECENT, dated.size())));
    }
}
