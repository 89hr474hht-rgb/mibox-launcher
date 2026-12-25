package com.gathin.launchos.tv;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import com.gathin.launchos.design.Focus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Films or Séries. The shortcuts go straight to a module (Nouveautés, Genres, Ma liste, Mieux notés), to every title
 * or to the search; only those that lead somewhere are there. The title is the newest one, or any well rated one with
 * "Surprise". The modules: Reprendre, a top 10, the newest, the genres, Favoris, the best rated, the decades, what is
 * in 4K, then the provider's own groups in the order chosen in Réglages, each ending with Tout voir. Main thread only.
 */
final class BrowsePage extends HubPage {
    private static final int ROW_ITEMS = 40;

    final Xtream.Section section;
    private final boolean movies;
    private final Map<Kind, View> chips = new HashMap<>();
    private final View forYou;
    /** What may be shown, as it was last worked out: Surprise picks from it. */
    private List<Item> all = new ArrayList<>();
    private int shownGeneration = -1, shownGroups = -1, shownHistory = -1, shownSaved = -1;
    private int work;

    /** What the other thread hands back. */
    private static final class Built {
        List<Item> all = new ArrayList<>();
        final List<Row> rows = new ArrayList<>();
        Item newest;
    }

    BrowsePage(MainActivity activity, View root, Xtream.Section section) {
        super(activity, root, 74);
        this.section = section;
        movies = section == Xtream.Section.MOVIES;
        forYou = chip(R.string.hub_for_you, 0, v -> {
            View to = defaultFocus();
            if (to != v) to.requestFocus();
        });
        forYou.setActivated(true);
        Ui.anchorLeft(forYou);
        chips.put(Kind.NEW, chip(R.string.home_new, 0, v -> jump(Kind.NEW)));
        chips.put(Kind.GENRES, chip(R.string.hub_genres, 0, v -> jump(Kind.GENRES)));
        chips.put(Kind.SAVED, chip(R.string.hub_saved, 0, v -> jump(Kind.SAVED)));
        chips.put(Kind.BEST, chip(R.string.sort_rating, 0, v -> jump(Kind.BEST)));
        for (View v : chips.values()) v.setVisibility(View.GONE);
        int name = movies ? R.string.browse_all_movies : R.string.browse_all_series;
        chip(name, 0, v -> grid(activity.getString(name), null, null, null));
        chip(R.string.nav_search, R.drawable.ic_search, v -> activity.startActivity(new Intent(activity, SearchActivity.class)
                .putExtra(SearchActivity.EXTRA_SECTION, section.name())));
        retry.setOnClickListener(v -> {
            status(activity.getString(R.string.loading_section), false);
            forYou.requestFocus();
            show(api);
        });
        surprise.setVisibility(View.VISIBLE);
        surprise.setOnClickListener(v -> surprise());
    }

    private View chip(int text, int icon, View.OnClickListener click) {
        TextView t = (TextView) LayoutInflater.from(activity).inflate(R.layout.item_hub_chip, top, false);
        t.setText(text);
        if (icon != 0) t.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        t.setOnClickListener(click);
        Focus.lift(t);
        top.addView(t);
        return t;
    }

    // ---- showing ----

    @Override
    void show(Xtream api) {
        this.api = api;
        Library lib = Library.of(section);
        if (api == null) return;
        if (lib.ready() && !empty() && shownGeneration == Library.generation() && shownGroups == Groups.version()
                && shownHistory == History.version() && shownSaved == Saved.version()) return;
        if (!lib.ready() && empty()) status(activity.getString(R.string.loading_section), false);
        lib.load(api, () -> {
            if (activity.isDestroyed()) return;
            if (lib.error() != null && !lib.ready()) status(lib.error().text(activity), true);
            else build();
        });
    }

    @Override
    void starred() {
        build();
    }

    /** Takes here what only the main thread may read, then works the modules out on another one. */
    private void build() {
        shownGeneration = Library.generation();
        shownGroups = Groups.version();
        shownHistory = History.version();
        shownSaved = Saved.version();
        Library lib = Library.of(section);
        Groups g = Groups.get(activity);
        Access access = Access.of(activity);
        List<Xtream.Category> cats = lib.categories() == null ? new ArrayList<>() : lib.categories();
        List<Xtream.Category> ordered = g == null ? cats : g.ordered(section, cats, false);
        Map<String, String> names = new HashMap<>(), panel = new HashMap<>();
        for (Xtream.Category c : cats) panel.put(c.id, c.name);
        for (Xtream.Category c : ordered) names.put(c.id, g == null ? Groups.panelName(section, c) : g.name(section, c));
        List<Item> resume = resume(access), saved = saved(access);
        Access.Shown shown = access.snapshot(section);
        List<Item> known = shown == null ? access.recent(section) : null;
        int mine = ++work;
        Bg.run(() -> {
            Built b = new Built();
            b.all = shown == null ? known : shown.items();
            List<Item> recent = Hub.newest(b.all, 200);
            for (Item i : recent) {
                if (b.newest == null && !(i.image.isEmpty() && i.backdrop.isEmpty())) b.newest = i;
            }
            add(b, Kind.RESUME, R.string.row_continue, CardView.Shape.WIDE, resume);
            add(b, Kind.TOP, R.string.hub_top, CardView.Shape.RANK, Hub.top(b.all));
            List<Item> fresh = Hub.once(recent);
            add(b, Kind.NEW, movies ? R.string.row_recent_movies : R.string.row_recent_series, CardView.Shape.POSTER,
                    new ArrayList<>(fresh.subList(0, Math.min(SHELF, fresh.size()))));
            List<Hub.Tile> genres = Hub.genres(b.all, new Hub.Genres(panel));
            if (!genres.isEmpty()) b.rows.add(Row.tiles(Kind.GENRES, activity.getString(R.string.hub_genres), genres));
            add(b, Kind.SAVED, R.string.hub_saved, CardView.Shape.POSTER, saved);
            add(b, Kind.BEST, R.string.sort_rating, CardView.Shape.POSTER, Hub.best(b.all, SHELF));
            List<Hub.Tile> decades = Hub.decades(b.all);
            if (!decades.isEmpty()) b.rows.add(Row.tiles(Kind.DECADES, activity.getString(R.string.hub_decades), decades));
            add(b, Kind.UHD, R.string.hub_uhd, CardView.Shape.POSTER, Hub.uhd(b.all, SHELF));
            Map<String, List<Item>> groups = Hub.byGroup(b.all);
            for (Xtream.Category c : ordered) {
                List<Item> l = groups.get(c.id);
                if (shown == null) b.rows.add(Row.group(c, names.get(c.id), null, -1));
                else if (l != null) b.rows.add(Row.group(c, names.get(c.id), Hub.newest(l, ROW_ITEMS), l.size()));
            }
            return b;
        }, (b, error) -> {
            if (mine != work || activity.isDestroyed()) return;
            if (b == null) {
                status(error.text(activity), true);
                return;
            }
            all = b.all;
            for (Map.Entry<Kind, View> c : chips.entrySet()) {
                boolean there = false;
                for (Row r : b.rows) there |= r.kind == c.getKey();
                c.getValue().setVisibility(there ? View.VISIBLE : View.GONE);
            }
            put(b.rows, b.newest, activity.getString(movies ? R.string.hero_label_movies : R.string.hero_label_series), false);
        });
    }

    private void add(Built b, Kind kind, int title, CardView.Shape shape, List<Item> items) {
        if (!items.isEmpty()) b.rows.add(new Row(kind, activity.getString(title), shape, items));
    }

    private List<Item> resume(Access access) {
        History h = History.get(activity);
        List<Item> stored = new ArrayList<>();
        if (h != null && movies) for (History.Entry e : h.films(20)) stored.add(e.film());
        else if (h != null) stored.addAll(h.recentSeries(20));
        return access.remembered(stored);
    }

    private List<Item> saved(Access access) {
        Saved saved = Saved.get(activity);
        List<Item> out = new ArrayList<>();
        if (saved == null) return out;
        for (Item i : access.remembered(saved.all())) if ((i.kind == Item.Kind.MOVIE) == movies) out.add(i);
        return out;
    }

    /** A group read on its own, for a panel that refuses its whole list. */
    @Override
    void fetch(Row r) {
        Library.of(section).loadCategory(api, r.category.id, () -> {
            List<Item> items = Access.of(activity).items(section, r.category.id);
            r.items = items == null ? new ArrayList<>() : Hub.newest(items, ROW_ITEMS);
            r.total = items == null ? -1 : items.size();
            root.post(() -> fetched(r));
        });
    }

    // ---- actions ----

    /** Any well rated title takes the page; again for another. */
    private void surprise() {
        List<Item> from = all;
        String not = heroItem == null ? "" : heroItem.id;
        long seed = System.nanoTime();
        Bg.run(() -> Hub.surprise(from, not, seed), (i, error) -> {
            if (i == null || activity.isDestroyed() || !Access.of(activity).shown(i)) return;
            hero(i, activity.getString(R.string.hub_surprise));
        });
    }

    @Override
    void rowShown(Row row) {
        View now = row == null || row.kind == Kind.RESUME || row.kind == Kind.TOP ? forYou : chips.get(row.kind);
        forYou.setActivated(now == forYou);
        for (View v : chips.values()) v.setActivated(v == now);
    }

    @Override
    void more(Row row) {
        if (row.kind == Kind.GROUP) grid(row.title, row.category.id, null, null);
    }

    @Override
    void tile(Row row, Hub.Tile tile, String name) {
        boolean genre = row.kind == Kind.GENRES;
        grid(name, null, genre ? tile.key : null, genre ? null : tile.key);
    }

    private void grid(String title, String category, String genre, String decade) {
        activity.startActivity(new Intent(activity, GridActivity.class)
                .putExtra(GridActivity.EXTRA_SECTION, section.name())
                .putExtra(GridActivity.EXTRA_CATEGORY, category)
                .putExtra(GridActivity.EXTRA_GENRE, genre)
                .putExtra(GridActivity.EXTRA_DECADE, decade)
                .putExtra(GridActivity.EXTRA_TITLE, title));
    }
}
