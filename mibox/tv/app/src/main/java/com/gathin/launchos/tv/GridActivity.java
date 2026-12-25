package com.gathin.launchos.tv;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.gathin.launchos.design.Focus;

import java.util.ArrayList;
import java.util.List;

/**
 * A whole group, a genre, a decade, or every film or series, as a grid of posters: Récents, A → Z, Mieux notés or
 * Année, and the most common genres as filters. The header stays at the top; the grid has as many columns as the
 * screen holds. Filtering and sorting are done on another thread: there can be tens of thousands of titles.
 */
public final class GridActivity extends RemoteActivity {
    static final String EXTRA_SECTION = "section", EXTRA_CATEGORY = "category", EXTRA_TITLE = "title";
    /** A genre as {@link Hub} names them, chosen from the start; or a decade ("1990"), the only one shown. */
    static final String EXTRA_GENRE = "genre", EXTRA_DECADE = "decade";
    private static final String PREFS = "grid";

    private enum Sort { RECENT, AZ, RATING, YEAR }

    private Xtream.Section section;
    private String categoryId, shownFor;
    private List<Item> items = new ArrayList<>();
    private Sort sort = Sort.RECENT;
    private RecyclerView grid;
    private TextView title, status, count;
    private final TextView[] sortViews = new TextView[Sort.values().length];
    private Cards.Adapter adapter;
    private int columns;
    /** The genre filter in use, or null for all. */
    private String genre;
    private final List<TextView> genreViews = new ArrayList<>();
    private Hub.Genres genres;
    private int decade, work;
    private boolean shown;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_grid);
        section = Xtream.Section.valueOf(getIntent().getStringExtra(EXTRA_SECTION));
        categoryId = getIntent().getStringExtra(EXTRA_CATEGORY);
        genre = state == null ? getIntent().getStringExtra(EXTRA_GENRE) : state.getString(EXTRA_GENRE);
        String d = getIntent().getStringExtra(EXTRA_DECADE);
        decade = d == null ? 0 : Integer.parseInt(d);
        title = findViewById(R.id.title);
        status = findViewById(R.id.status);
        count = findViewById(R.id.count);
        grid = findViewById(R.id.grid);
        columns = columns();
        grid.setLayoutManager(new GridLayoutManager(this, columns));
        int gap = Ui.dp(this, 14);   // a focused poster grows upwards: it stays clear of the title above it
        grid.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(android.graphics.Rect out, View v, RecyclerView parent, RecyclerView.State state) {
                out.bottom = gap;
            }
        });
        grid.setItemAnimator(null);
        adapter = new Cards.Adapter(CardView.Shape.POSTER, new Cards.Listener() {
            @Override
            public void focused(Item item) {
            }

            @Override
            public void clicked(Item item, int position) {
                startActivity(item.kind == Item.Kind.SERIES ? SeriesActivity.intent(GridActivity.this, item, false)
                        : MovieActivity.intent(GridActivity.this, item));
            }
        });
        grid.setAdapter(adapter);
        try {
            sort = Sort.valueOf(getSharedPreferences(PREFS, MODE_PRIVATE).getString("sort", Sort.RECENT.name()));
        } catch (IllegalArgumentException e) {
            sort = Sort.RECENT;
        }
        LinearLayout sorts = findViewById(R.id.sorts);
        int[] names = {R.string.sort_recent, R.string.sort_az, R.string.sort_rating, R.string.sort_year};
        int[] icons = {R.drawable.ic_history, R.drawable.ic_text, R.drawable.ic_star_line, R.drawable.ic_guide};
        for (Sort s : Sort.values()) {
            TextView t = (TextView) LayoutInflater.from(this).inflate(R.layout.item_sort_pill, sorts, false);
            t.setText(names[s.ordinal()]);
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(icons[s.ordinal()], 0, 0, 0);
            t.setOnClickListener(v -> {
                sort = s;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("sort", s.name()).apply();
                apply();
            });
            Focus.lift(t);
            sorts.addView(t);
            sortViews[s.ordinal()] = t;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(EXTRA_GENRE, genre);
    }

    /** The titles, read again when what may be shown changed while the grid was away (the parental code, a refresh). */
    @Override
    protected void onStart() {
        super.onStart();
        String now = Groups.version() + "|" + Library.generation();
        if (now.equals(shownFor)) return;
        shownFor = now;
        Account a = AccountStore.load(this);
        Library lib = Library.of(section);
        status.setText(R.string.loading);
        status.setVisibility(View.VISIBLE);
        lib.load(a == null ? null : new Xtream(a), () -> {
            if (isDestroyed()) return;
            if (categoryId == null) {
                Access.Shown whole = Access.of(this).snapshot(section);
                read(whole, whole == null ? Access.of(this).known(section) : null);
            } else {
                lib.loadCategory(a == null ? null : new Xtream(a), categoryId, () -> {
                    if (!isDestroyed()) read(null, Access.of(this).items(section, categoryId));
                });
            }
        });
    }

    /** Takes the titles (whole: still to go through), and works out their genres. */
    private void read(Access.Shown whole, List<Item> some) {
        java.util.Map<String, String> groups = new java.util.HashMap<>();
        List<Xtream.Category> cats = Library.of(section).categories();
        if (cats != null) for (Xtream.Category c : cats) groups.put(c.id, c.name);
        int mine = ++work;
        Bg.run(() -> {
            List<Item> l = new ArrayList<>();
            for (Item i : whole != null ? whole.items() : some == null ? l : some) {
                if (decade == 0 || Hub.decade(i.year) == decade) l.add(i);
            }
            Hub.Genres g = new Hub.Genres(groups);
            return new Object[]{l, g, Hub.genres(l, g)};
        }, (r, error) -> {
            if (mine != work || isDestroyed()) return;
            if (r == null) {
                status.setText(error.text(this));
                return;
            }
            @SuppressWarnings("unchecked") List<Item> l = (List<Item>) r[0];
            @SuppressWarnings("unchecked") List<Hub.Tile> tiles = (List<Hub.Tile>) r[2];
            items = l;
            genres = (Hub.Genres) r[1];
            pills(tiles);
            apply();
        });
    }

    /** How many posters fit across: the grid's width over a card's (poster plus its margins). */
    private int columns() {
        float density = getResources().getDisplayMetrics().density;
        float widthDp = getResources().getDisplayMetrics().widthPixels / density - 86;
        float cardDp = CardView.width(CardView.Shape.POSTER) + 10;
        return Math.max(3, (int) (widthDp / cardDp));
    }

    /** The most common genres among the titles, as filter pills (none when nothing says their genres). */
    private void pills(List<Hub.Tile> tiles) {
        List<String> top = new ArrayList<>();
        for (Hub.Tile t : tiles) top.add(t.key);
        if (genre != null && !top.contains(genre)) top.add(0, genre);
        LinearLayout row = findViewById(R.id.genres);
        row.removeAllViews();
        genreViews.clear();
        findViewById(R.id.genres_scroll).setVisibility(top.size() < 2 ? View.GONE : View.VISIBLE);
        if (top.size() < 2) return;
        top.add(0, null);
        for (String g : top) {
            TextView t = (TextView) LayoutInflater.from(this).inflate(R.layout.item_sort_pill, row, false);
            t.setText(g == null ? getString(R.string.grid_all_genres) : g);
            t.setTag(g);
            t.setOnClickListener(v -> {
                genre = g;
                apply();
            });
            Focus.lift(t);
            row.addView(t);
            genreViews.add(t);
        }
    }

    private void apply() {
        for (Sort s : Sort.values()) {
            sortViews[s.ordinal()].setSelected(s == sort);
            sortViews[s.ordinal()].setActivated(s == sort);   // the chips in use in the accent
        }
        for (TextView t : genreViews) {
            boolean on = java.util.Objects.equals(t.getTag(), genre);
            t.setSelected(on);
            t.setActivated(on);
        }
        title.setText(genre == null ? getIntent().getStringExtra(EXTRA_TITLE) : genre);
        List<Item> from = items;
        Hub.Genres told = genres;
        String only = genre;
        Sort by = sort;
        int mine = ++work;
        Bg.run(() -> arrange(from, told, only, by), (l, error) -> {
            if (mine == work && !isDestroyed() && l != null) put(l);
        });
    }

    private static List<Item> arrange(List<Item> items, Hub.Genres genres, String genre, Sort sort) {
        List<Item> l = new ArrayList<>();
        synchronized (genres) {
            for (Item i : items) if (genre == null || genres.of(i).contains(genre)) l.add(i);
        }
        switch (sort) {
            case RECENT:
                l.sort((x, y) -> Long.compare(y.added, x.added));
                break;
            case AZ:
                l.sort((x, y) -> x.key.compareTo(y.key));
                break;
            case RATING:
                l.sort((x, y) -> Float.compare(y.rating > Hub.TOO_GOOD ? 0 : y.rating, x.rating > Hub.TOO_GOOD ? 0 : x.rating));
                break;
            case YEAR:
                l.sort((x, y) -> y.year != x.year ? Integer.compare(y.year, x.year) : Long.compare(y.added, x.added));
                break;
        }
        return l;
    }

    private void put(List<Item> l) {
        adapter.set(l, -1);
        count.setText(getResources().getQuantityString(R.plurals.count_titles, l.size(), l.size()));
        status.setVisibility(l.isEmpty() ? View.VISIBLE : View.GONE);
        status.setText(R.string.empty);
        grid.scrollToPosition(0);
        // Android puts the first focus on the header while the titles are read: they take it, unless the remote was used.
        boolean first = !shown && guard.presses() == 0;
        shown = true;
        if (first || getCurrentFocus() == null || !Root.inside(getCurrentFocus(), findViewById(R.id.header))) {
            grid.post(() -> {
                View poster = grid.getLayoutManager() == null ? null : grid.getLayoutManager().findViewByPosition(0);
                if (poster != null) poster.requestFocus();
                else sortViews[sort.ordinal()].requestFocus();
            });
        }
    }

    @Override
    boolean remote(KeyEvent e) {
        // Up from the first line of posters goes to the order buttons, onto the one in use.
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP) {
            View f = getCurrentFocus();
            if (f != null && Root.inside(f, grid)) {
                RecyclerView.ViewHolder h = grid.findContainingViewHolder(f);
                if (h != null && h.getBindingAdapterPosition() < columns) {
                    View chosen = null;
                    for (TextView t : genreViews) if (t.isSelected()) chosen = t;
                    (chosen != null ? chosen : sortViews[sort.ordinal()]).requestFocus();
                    return true;
                }
            }
        }
        return super.remote(e);
    }
}
