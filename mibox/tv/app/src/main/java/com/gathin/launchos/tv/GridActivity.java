package com.gathin.launchos.tv;

import android.app.Activity;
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
 * A whole group, or every film or series, as a grid of posters: Récents, A → Z, Mieux notés or Année, and the most
 * common genres as filters. The header stays at the top; the grid has as many columns as the screen holds.
 */
public final class GridActivity extends Activity {
    static final String EXTRA_SECTION = "section", EXTRA_CATEGORY = "category", EXTRA_TITLE = "title";
    private static final String PREFS = "grid";
    /** At most this many genre filters, the most common first. */
    private static final int GENRES = 10;

    private enum Sort { RECENT, AZ, RATING, YEAR }

    private Xtream.Section section;
    private String categoryId, shownFor;
    private List<Item> items = new ArrayList<>();
    private Sort sort = Sort.RECENT;
    private RecyclerView grid;
    private TextView status, count;
    private final TextView[] sortViews = new TextView[Sort.values().length];
    private Cards.Adapter adapter;
    private int columns;
    /** The genre filter in use, or null for all. */
    private String genre;
    private final List<TextView> genreViews = new ArrayList<>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_grid);
        section = Xtream.Section.valueOf(getIntent().getStringExtra(EXTRA_SECTION));
        categoryId = getIntent().getStringExtra(EXTRA_CATEGORY);
        ((TextView) findViewById(R.id.title)).setText(getIntent().getStringExtra(EXTRA_TITLE));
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
        adapter = new Cards.Adapter(Cards.Shape.POSTER, new Cards.Listener() {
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
                items = new ArrayList<>(Access.of(this).known(section));
                genres();
                apply();
            } else {
                lib.loadCategory(a == null ? null : new Xtream(a), categoryId, () -> {
                    if (isDestroyed()) return;
                    List<Item> l = Access.of(this).items(section, categoryId);
                    items = l == null ? new ArrayList<>() : new ArrayList<>(l);
                    genres();
                    apply();
                });
            }
        });
    }

    /** How many posters fit across: the grid's width over a card's (poster plus its margins). */
    private int columns() {
        float density = getResources().getDisplayMetrics().density;
        float widthDp = getResources().getDisplayMetrics().widthPixels / density - 86;
        float cardDp = getResources().getDimension(R.dimen.poster_width) / density + 12;
        return Math.max(3, (int) (widthDp / cardDp));
    }

    /** The most common genres among the titles, as filter pills (none when the panel gives no genres). */
    private void genres() {
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        for (Item i : items) {
            String g = Smart.firstGenre(i.genre);
            if (!g.isEmpty()) counts.merge(g, 1, Integer::sum);
        }
        List<String> top = new ArrayList<>(counts.keySet());
        top.sort((a, b) -> counts.get(b).equals(counts.get(a)) ? a.compareTo(b) : counts.get(b) - counts.get(a));
        if (top.size() > GENRES) top = top.subList(0, GENRES);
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
        List<Item> l = new ArrayList<>();
        for (Item i : items) if (genre == null || genre.equals(Smart.firstGenre(i.genre))) l.add(i);
        switch (sort) {
            case RECENT:
                l.sort((x, y) -> Long.compare(y.added, x.added));
                break;
            case AZ:
                l.sort((x, y) -> x.key.compareTo(y.key));
                break;
            case RATING:
                l.sort((x, y) -> Float.compare(y.rating, x.rating));
                break;
            case YEAR:
                l.sort((x, y) -> y.year != x.year ? Integer.compare(y.year, x.year) : Long.compare(y.added, x.added));
                break;
        }
        adapter.set(l, -1);
        count.setText(getResources().getQuantityString(R.plurals.count_titles, l.size(), l.size()));
        status.setVisibility(l.isEmpty() ? View.VISIBLE : View.GONE);
        status.setText(R.string.empty);
        grid.scrollToPosition(0);
        if (getCurrentFocus() == null || !Root.inside(getCurrentFocus(), findViewById(R.id.header))) {
            grid.post(() -> {
                View first = grid.getLayoutManager() == null ? null : grid.getLayoutManager().findViewByPosition(0);
                if (first != null) first.requestFocus();
                else sortViews[sort.ordinal()].requestFocus();
            });
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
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
        return super.dispatchKeyEvent(e);
    }
}
