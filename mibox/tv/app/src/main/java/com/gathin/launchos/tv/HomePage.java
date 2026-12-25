package com.gathin.launchos.tv;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.gathin.launchos.design.Focus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Accueil. The shortcuts are the app's four places (Direct, Guide TV, Films, Séries) with what each one holds. The
 * title is what is being watched, else the newest film or series. The modules: Reprendre, the owner's channels with
 * what is on them now, a top 10, the novelties and Favoris, films and series together. Main thread only.
 */
final class HomePage extends HubPage {
    private static final int CHANNELS = 16;
    private static final long MINUTE_MS = 60_000;

    private final TextView[] counts = new TextView[4];
    private int shownGeneration = -1, shownHistory = -1, shownGroups = -1, shownSaved = -1;
    private int work;
    /** What is on now moves on by itself, once a minute, while this page is the one in front. */
    private final Runnable minute = new Runnable() {
        @Override
        public void run() {
            if (!activity.showing(HomePage.this)) return;
            tick();
            root.postDelayed(this, MINUTE_MS);
        }
    };

    private static final class Built {
        final List<Row> rows = new ArrayList<>();
        int channels, films, series;
        Item newest;
    }

    HomePage(MainActivity activity, View root) {
        super(activity, root, 94);
        View first = place(0, R.string.nav_tv, R.drawable.ic_live, v -> activity.go(Xtream.Section.LIVE));
        Ui.anchorLeft(first);
        place(1, R.string.nav_guide, R.drawable.ic_guide, v -> activity.startActivity(new Intent(activity, GuideActivity.class)));
        place(2, R.string.nav_movies, R.drawable.ic_movie, v -> activity.go(Xtream.Section.MOVIES));
        place(3, R.string.nav_series, R.drawable.ic_series, v -> activity.go(Xtream.Section.SERIES));
        counts[1].setText(R.string.home_guide_sub);
    }

    private View place(int at, int name, int icon, View.OnClickListener click) {
        View v = LayoutInflater.from(activity).inflate(R.layout.item_hub_place, top, false);
        ((ImageView) v.findViewById(R.id.place_icon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.place_name)).setText(name);
        counts[at] = v.findViewById(R.id.place_count);
        v.setOnClickListener(click);
        Focus.lift(v, Focus.SCALE_LARGE);
        top.addView(v);
        return v;
    }

    // ---- showing ----

    @Override
    void show(Xtream api) {
        this.api = api;
        if (api == null) return;
        root.removeCallbacks(minute);
        root.postDelayed(minute, MINUTE_MS);
        boolean same = shownGeneration == Library.generation() && shownHistory == History.version()
                && shownGroups == Groups.version() && shownSaved == Saved.version() && !empty();
        if (same) {
            tick();
            return;
        }
        if (empty()) status(activity.getString(R.string.loading), false);
        build();
        for (Xtream.Section s : Xtream.Section.values()) {
            Library lib = Library.of(s);
            if (lib.ready()) continue;
            lib.load(api, () -> {
                if (!activity.isDestroyed()) build();
            });
        }
    }

    @Override
    void starred() {
        build();
    }

    /** The modules from what is known now; called again as each list arrives. */
    private void build() {
        shownGeneration = Library.generation();
        shownHistory = History.version();
        shownGroups = Groups.version();
        shownSaved = Saved.version();
        Access access = Access.of(activity);
        List<Item> resume = resume(access), channels = channels(access);
        Saved kept = Saved.get(activity);
        List<Item> saved = kept == null ? new ArrayList<>() : access.remembered(kept.all());
        Access.Shown live = access.snapshot(Xtream.Section.LIVE), films = access.snapshot(Xtream.Section.MOVIES),
                series = access.snapshot(Xtream.Section.SERIES);
        // A panel that refuses its whole lists: what was read of them so far.
        List<Item> someFilms = films == null ? access.recent(Xtream.Section.MOVIES) : null;
        List<Item> someSeries = series == null ? access.recent(Xtream.Section.SERIES) : null;
        int mine = ++work;
        Bg.run(() -> {
            Built b = new Built();
            List<Item> f = films == null ? someFilms : films.items(), s = series == null ? someSeries : series.items();
            b.channels = live == null ? 0 : live.items().size();
            b.films = films == null ? 0 : f.size();
            b.series = series == null ? 0 : s.size();
            List<Item> newFilms = Hub.once(Hub.newest(f, 200)), newSeries = Hub.once(Hub.newest(s, 200));
            List<Item> fresh = newest(newFilms, newSeries, SHELF);
            if (!fresh.isEmpty()) b.newest = newFilms.isEmpty() ? newSeries.get(0) : newFilms.get(0);
            add(b, Kind.RESUME, R.string.home_resume, CardView.Shape.WIDE, resume);
            add(b, Kind.NOW, R.string.home_now, CardView.Shape.NOW, channels);
            add(b, Kind.TOP, R.string.hub_top, CardView.Shape.RANK, Hub.top(f, s));
            add(b, Kind.NEW, R.string.home_new, CardView.Shape.POSTER, fresh);
            add(b, Kind.SAVED, R.string.hub_saved, CardView.Shape.POSTER,
                    new ArrayList<>(saved.subList(0, Math.min(SHELF, saved.size()))));
            return b;
        }, (b, error) -> {
            if (mine != work || activity.isDestroyed()) return;
            boolean loading = false;
            for (Xtream.Section s : Xtream.Section.values()) loading |= Library.of(s).loading();
            if (b == null || b.rows.isEmpty()) {
                status(b == null ? error.text(activity) : activity.getString(loading ? R.string.loading : R.string.home_empty), false);
                return;
            }
            count(0, R.plurals.count_channels, b.channels);
            count(2, R.plurals.count_titles, b.films);
            count(3, R.plurals.count_titles, b.series);
            put(b.rows, !resume.isEmpty() ? resume.get(0) : b.newest,
                    activity.getString(resume.isEmpty() ? R.string.home_label_new : R.string.home_label_resume), !resume.isEmpty());
        });
    }

    private void count(int at, int plural, int n) {
        counts[at].setText(n == 0 ? "" : activity.getResources().getQuantityString(plural, n, n));
        counts[at].setVisibility(n == 0 ? View.GONE : View.VISIBLE);
    }

    private void add(Built b, Kind kind, int title, CardView.Shape shape, List<Item> items) {
        if (!items.isEmpty()) b.rows.add(new Row(kind, activity.getString(title), shape, items));
    }

    /**
     * Films and series together, by when they came; a panel that dates neither gives one of each in turn. Each list is
     * in its own order already. Pure.
     */
    static List<Item> newest(List<Item> films, List<Item> series, int max) {
        List<Item> out = new ArrayList<>();
        int f = 0, s = 0;
        while (out.size() < max && (f < films.size() || s < series.size())) {
            boolean film;
            if (f >= films.size()) film = false;
            else if (s >= series.size()) film = true;
            else if (films.get(f).added == series.get(s).added) film = f <= s;
            else film = films.get(f).added > series.get(s).added;
            out.add(film ? films.get(f++) : series.get(s++));
        }
        return out;
    }

    /** Films stopped part way and series under way, the most recent first. */
    private List<Item> resume(Access access) {
        History h = History.get(activity);
        List<Item> out = new ArrayList<>();
        if (h == null) return out;
        List<Object[]> dated = new ArrayList<>();
        for (History.Entry e : h.films(SHELF)) {
            Item film = access.remembered(e.film());
            if (film != null) dated.add(new Object[]{e.at, film});
        }
        for (Item s : h.recentSeries(SHELF)) {
            Item known = access.remembered(s);
            if (known != null) dated.add(new Object[]{s.added * 1000, known});
        }
        dated.sort((x, y) -> Long.compare((Long) y[0], (Long) x[0]));
        for (Object[] d : dated) if (out.size() < SHELF) out.add((Item) d[1]);
        return out;
    }

    /**
     * The channels starred by hand, then the most watched, without hidden ones; for somebody who has neither yet, the
     * first ones of the national list.
     */
    private List<Item> channels(Access access) {
        List<Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Channels chs = Channels.get(activity);
        History h = History.get(activity);
        List<Item> picked = new ArrayList<>();
        if (chs != null) picked.addAll(chs.starredItems());
        if (h != null) picked.addAll(h.favourites(CHANNELS));
        for (Item c : access.remembered(picked)) if (out.size() < CHANNELS && seen.add(c.id)) out.add(c);
        List<Item> all = out.size() < 4 ? access.all(Xtream.Section.LIVE) : null;
        if (all == null) return out;
        List<Item> national = new ArrayList<>();
        Set<Integer> numbers = new HashSet<>();
        for (Item c : out) numbers.add(Smart.tntFolded(c.key));
        for (Item c : all) if (Smart.tntFolded(c.key) > 0 && numbers.add(Smart.tntFolded(c.key))) national.add(c);
        national.sort((x, y) -> Integer.compare(Smart.tntFolded(x.key), Smart.tntFolded(y.key)));
        for (Item c : national) if (out.size() < 8 && seen.add(c.id)) out.add(c);
        return out;
    }

    @Override
    String kind(Item i) {
        return activity.getString(i.kind == Item.Kind.SERIES ? R.string.home_kind_series
                : i.kind == Item.Kind.LIVE ? R.string.home_kind_live : R.string.home_kind_film);
    }
}
