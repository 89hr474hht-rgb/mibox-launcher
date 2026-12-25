package com.gathin.launchos.tv;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.gathin.launchos.design.Focus;
import com.gathin.launchos.design.Motion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Accueil. The hero (what is being watched, else the newest film or series, its picture filling the page) with
 * Reprendre or Regarder, Plus d'infos and the star; along the foot, the shelves: Reprendre, Direct (the starred and
 * the most watched channels), Nouveautés (films and series together), Favoris (the starred films and series).
 * A focused card takes over the hero after a short pause (fast scrolling stays light); Up and Down between shelves go
 * through {@link ShelfNavigator}. The low shelves (Reprendre, Direct) sit under the whole hero; for a shelf of posters
 * they rise and the actions step aside. Skeletons hold the shelves' place while the lists load. Main thread only.
 */
final class HomePage {
    private static final int SHELF = 30;
    private static final int CHANNELS = 16;
    private static final long SPOT_DELAY_MS = 180, PICTURE_DELAY_MS = 420, INFO_DELAY_MS = 550;
    private static final int SKELETON_CARDS = 5;
    private static final long RISE_MS = 320;
    private static final int HERO_RISE_DP = 20;

    private static final class Shelf {
        final String key, title;
        final Cards.Shape shape;
        final List<Item> items;

        Shelf(String key, String title, Cards.Shape shape, List<Item> items) {
            this.key = key;
            this.title = title;
            this.shape = shape;
            this.items = items;
        }
    }

    private final MainActivity activity;
    final View root;
    private final Backdrop backdrop;
    private final View hero, buttons, skeleton, star;
    private final TextView label, title, meta, plot, play, status;
    private final RecyclerView rowsView;
    private final LinearLayoutManager rowsLayout;
    private final ShelfAdapter adapter = new ShelfAdapter();
    private final RecyclerView.RecycledViewPool pool = new RecyclerView.RecycledViewPool();
    private final Map<String, Integer> positions = new HashMap<>();
    private final ShelfNavigator shelves;

    private Xtream api;
    private Item heroItem;
    private boolean heroResume;
    /** Whether the hero's buttons are on screen. */
    private boolean actions = true;
    private Item pending;
    private int shownGeneration = -1, shownHistory = -1, shownGroups = -1, shownSaved = -1;
    /** How far the shelves sit below their highest place while the hero has all its room. */
    private final float rest;
    private boolean risen;
    /** The page was asked for its focus while it was still empty. */
    private boolean waiting;
    private final Runnable spotNow = () -> spot(pending);
    private final Runnable pictureNow = () -> picture(pending);
    private final Runnable infoNow = () -> info(pending);

    HomePage(MainActivity activity, View root) {
        this.activity = activity;
        this.root = root;
        backdrop = new Backdrop(root.findViewById(R.id.backdrop_a), root.findViewById(R.id.backdrop_b));
        hero = root.findViewById(R.id.home_hero);
        buttons = root.findViewById(R.id.home_buttons);
        skeleton = root.findViewById(R.id.home_skeleton);
        label = root.findViewById(R.id.home_label);
        title = root.findViewById(R.id.home_title);
        meta = root.findViewById(R.id.home_meta);
        plot = root.findViewById(R.id.home_plot);
        play = root.findViewById(R.id.home_play);
        status = root.findViewById(R.id.home_status);
        rowsView = root.findViewById(R.id.home_rows);
        rowsLayout = ShelfNavigator.layout(activity);
        rowsView.setLayoutManager(rowsLayout);
        rowsView.setAdapter(adapter);
        rowsView.setItemAnimator(null);
        shelves = new ShelfNavigator(rowsView, rowsLayout, positions, h -> {
            Shelf s = ((ShelfAdapter.Holder) h).shelf;
            return s == null ? null : s.key;
        });
        play.setOnClickListener(v -> {
            if (heroItem != null) play(heroItem);
        });
        root.findViewById(R.id.home_info).setOnClickListener(v -> {
            if (heroItem != null) open(heroItem);
        });
        Focus.lift(play);
        Focus.lift(root.findViewById(R.id.home_info));
        star = root.findViewById(R.id.home_star);
        Focus.lift(star);
        Stars.bind(activity, star, () -> heroItem, this::build);
        rest = activity.getResources().getDimension(R.dimen.rows_height)
                - activity.getResources().getDimension(R.dimen.low_row_height);
        rowsView.setTranslationY(rest);
        shelves.setBase(rest);
        LinearLayout cards = root.findViewById(R.id.home_skeleton_cards);
        for (int i = 0; i < SKELETON_CARDS; i++) {
            SkeletonView s = new SkeletonView(activity);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    activity.getResources().getDimensionPixelSize(R.dimen.wide_width),
                    activity.getResources().getDimensionPixelSize(R.dimen.wide_height));
            lp.setMarginEnd(Ui.dp(activity, 10));
            cards.addView(s, lp);
        }
    }

    // ---- showing ----

    void show(Xtream api) {
        this.api = api;
        if (api == null) return;
        boolean same = shownGeneration == Library.generation() && shownHistory == History.version()
                && shownGroups == Groups.version() && shownSaved == Saved.version() && adapter.getItemCount() > 0;
        if (same) return;
        if (adapter.getItemCount() == 0) skeleton.setVisibility(View.VISIBLE);
        build();
        for (Xtream.Section s : Xtream.Section.values()) {
            Library lib = Library.of(s);
            if (lib.ready()) continue;
            lib.load(api, () -> {
                if (!activity.isDestroyed()) build();
            });
        }
    }

    /** The shelves from what is known now; called again as each list arrives. */
    private void build() {
        shownGeneration = Library.generation();
        shownHistory = History.version();
        shownGroups = Groups.version();
        shownSaved = Saved.version();
        List<Shelf> shelves = new ArrayList<>();
        List<Item> resume = resume();
        if (!resume.isEmpty()) {
            shelves.add(new Shelf("resume", activity.getString(R.string.home_resume), Cards.Shape.WIDE, resume));
        }
        List<Item> channels = channels();
        if (!channels.isEmpty()) {
            shelves.add(new Shelf("channels", activity.getString(R.string.home_direct), Cards.Shape.LOGO, channels));
        }
        List<Item> films = recent(Xtream.Section.MOVIES);
        List<Item> series = recent(Xtream.Section.SERIES);
        if (!films.isEmpty() || !series.isEmpty()) {
            shelves.add(new Shelf("new", activity.getString(R.string.home_new), Cards.Shape.POSTER,
                    newest(films, series, SHELF)));
        }
        Saved saved = Saved.get(activity);
        List<Item> starred = saved == null ? new ArrayList<>() : Access.of(activity).remembered(saved.all());
        if (!starred.isEmpty()) {
            shelves.add(new Shelf("saved", activity.getString(R.string.home_saved), Cards.Shape.POSTER,
                    new ArrayList<>(starred.subList(0, Math.min(SHELF, starred.size())))));
        }
        boolean loading = false;
        for (Xtream.Section s : Xtream.Section.values()) loading |= Library.of(s).loading();
        adapter.set(shelves);
        skeleton.setVisibility(shelves.isEmpty() && loading ? View.VISIBLE : View.GONE);
        status.setVisibility(shelves.isEmpty() && !loading ? View.VISIBLE : View.GONE);
        status.setText(R.string.home_empty);

        // The hero: what is being watched, else the newest film, else the newest series.
        heroResume = !resume.isEmpty();
        Item h = heroResume ? resume.get(0) : !films.isEmpty() ? films.get(0) : !series.isEmpty() ? series.get(0) : null;
        boolean changed = h == null ? heroItem != null : heroItem == null || !h.id.equals(heroItem.id);
        heroItem = h;
        if (changed || title.getText().length() == 0) showHero();
        if (waiting && heroItem != null) {
            // The page was entered before there was anything on it: the focus Android put somewhere goes to the hero,
            // unless the remote was used in the meantime.
            waiting = false;
            View f = activity.getCurrentFocus();
            if (activity.showingHome() && (f == null || f.getId() == R.id.nav_home || Root.inside(f, root))) play.requestFocus();
        }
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
    private List<Item> resume() {
        History h = History.get(activity);
        List<Item> out = new ArrayList<>();
        if (h == null) return out;
        List<Object[]> dated = new ArrayList<>();
        Access access = Access.of(activity);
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

    /** The channels starred by hand, then the most watched, without hidden ones. */
    private List<Item> channels() {
        List<Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Channels chs = Channels.get(activity);
        History h = History.get(activity);
        List<Item> picked = new ArrayList<>();
        if (chs != null) picked.addAll(chs.starredItems());
        if (h != null) picked.addAll(h.favourites(CHANNELS));
        for (Item c : Access.of(activity).remembered(picked)) {
            if (out.size() < CHANNELS && seen.add(c.id)) out.add(c);
        }
        return out;
    }

    /** A section's newest titles that may be shown. */
    private List<Item> recent(Xtream.Section s) {
        List<Item> l = Access.of(activity).recent(s);
        return new ArrayList<>(l.subList(0, Math.min(SHELF, l.size())));
    }

    // ---- the hero ----

    private void showHero() {
        buttons.setVisibility(heroItem == null ? View.GONE : View.VISIBLE);
        if (heroItem == null) {
            label.setText("");
            title.setText(R.string.nav_home);
            meta.setText("");
            plot.setText("");
            backdrop.clear();
            return;
        }
        label.setText(heroResume ? R.string.home_label_resume : R.string.home_label_new);
        play.setText(heroResume ? R.string.hero_resume : R.string.hero_play);
        Stars.show(star, heroItem);
        fill(heroItem);
        picture(heroItem);
        info(heroItem);
    }

    private void fill(Item i) {
        title.setText(i.kind == Item.Kind.LIVE ? LivePage.display(activity, i) : i.title);
        Xtream.VodInfo vi = i.kind == Item.Kind.MOVIE ? Details.cached(i.id) : null;
        String genre = vi != null && !vi.genre.isEmpty() ? vi.genre : i.genre;
        int year = i.year != 0 ? i.year : vi != null ? vi.year : 0;
        float rating = i.rating > 0 ? i.rating : vi != null ? vi.rating : 0;
        String kind = activity.getString(i.kind == Item.Kind.SERIES ? R.string.home_kind_series
                : i.kind == Item.Kind.LIVE ? R.string.home_kind_live : R.string.home_kind_film);
        String length = vi != null && vi.seconds > 0 ? Players.duration(vi.seconds * 1000L) : "";
        meta.setText(Ui.meta(kind, year > 0 ? String.valueOf(year) : "", length, Smart.firstGenre(genre), Ui.rating(rating), i.tag));
        String p = vi != null && !vi.plot.isEmpty() ? vi.plot : i.plot;
        plot.setText(p);
    }

    private void picture(Item i) {
        if (i == null) return;
        if (i.kind == Item.Kind.LIVE) {
            // A channel only has a logo: stretched over the page it would be a blur behind the text.
            backdrop.of(i.title);
            return;
        }
        Xtream.VodInfo vi = i.kind == Item.Kind.MOVIE ? Details.cached(i.id) : null;
        backdrop.of(i.title, vi != null ? vi.backdrop : "", i.backdrop, vi != null ? vi.poster : "", i.image);
    }

    private void info(Item i) {
        if (i == null || i.kind != Item.Kind.MOVIE || api == null || Details.cached(i.id) != null) return;
        Details.get(api, i.id, vi -> {
            if (vi == null || activity.isDestroyed()) return;
            Item showing = pending != null ? pending : heroItem;
            if (showing != null && showing.id.equals(i.id)) {
                fill(i);
                picture(i);
            }
        });
    }

    /** A card got the focus: the hero follows it a moment later. */
    private void cardFocused(Shelf shelf, Item item) {
        pending = item;
        boolean poster = shelf.shape == Cards.Shape.POSTER;
        rise(poster);
        // The buttons act on the hero's title: they step aside while the page tells about another one.
        actions(!poster && item != null && heroItem != null && item.kind == heroItem.kind && item.id.equals(heroItem.id));
        root.removeCallbacks(spotNow);
        root.removeCallbacks(pictureNow);
        root.removeCallbacks(infoNow);
        if (item == null) return;
        label.setText(shelf.title);
        root.postDelayed(spotNow, SPOT_DELAY_MS);
        root.postDelayed(pictureNow, PICTURE_DELAY_MS);
        root.postDelayed(infoNow, INFO_DELAY_MS);
    }

    private void spot(Item i) {
        if (i != null) fill(i);
    }

    /** The shelves rise for a row of posters and come back for the hero. */
    private void rise(boolean up) {
        if (up == risen) return;
        risen = up;
        float y = up ? 0 : rest;
        shelves.setBase(y);
        rowsView.animate().cancel();
        hero.animate().cancel();
        // The text follows the shelves up, into the room the actions leave.
        float with = up ? -Ui.dp(activity, HERO_RISE_DP) : 0;
        if (!Motion.on()) {
            rowsView.setTranslationY(y);
            hero.setTranslationY(with);
            return;
        }
        hero.animate().translationY(with).setDuration(RISE_MS).setInterpolator(Motion.ENTER).start();
        rowsView.animate().translationY(y).setDuration(RISE_MS).setInterpolator(Motion.ENTER).start();
    }

    private void actions(boolean shown) {
        if (shown == actions) return;
        actions = shown;
        buttons.animate().cancel();
        if (Motion.on()) buttons.animate().alpha(shown ? 1f : 0f).setDuration(Motion.MEDIUM).start();
        else buttons.setAlpha(shown ? 1f : 0f);
    }

    /** The focus moved on this page: back on the hero's buttons, the hero shows its own title again. */
    void focusChanged(View now) {
        if (Root.inside(now, buttons)) {
            rise(false);
            actions(true);
        }
        if (Root.inside(now, buttons) && pending != null) {
            pending = null;
            root.removeCallbacks(spotNow);
            root.removeCallbacks(pictureNow);
            root.removeCallbacks(infoNow);
            showHero();
        }
    }

    // ---- opening ----

    private void open(Item i) {
        if (i.kind == Item.Kind.LIVE) activity.playChannel(i);
        else if (i.kind == Item.Kind.SERIES) activity.startActivity(SeriesActivity.intent(activity, i, false));
        else activity.startActivity(MovieActivity.intent(activity, i));
    }

    private void play(Item i) {
        if (i.kind == Item.Kind.LIVE) {
            activity.playChannel(i);
        } else if (i.kind == Item.Kind.SERIES) {
            activity.startActivity(SeriesActivity.intent(activity, i, true));
        } else if (api != null) {
            History h = History.get(activity);
            activity.startActivity(PlayerActivity.film(activity, i, h == null ? 0 : h.position(Item.Kind.MOVIE, i.id)));
        }
    }

    // ---- focus ----

    View defaultFocus() {
        if (heroItem != null) return play;
        View card = shelves.cardIn(0, -1);
        waiting = card == null;
        return card;
    }

    /** True while the focus is above the shelves (the bar stays shown). */
    boolean atTop(View focused) {
        return !Root.inside(focused, rowsView);
    }

    /** Where an arrow goes inside the page; null hands it to the main screen (Left: the rail; else nothing moves). */
    View route(View focused, int direction, View proposed) {
        boolean inRows = Root.inside(focused, rowsView);
        if (inRows) {
            RecyclerView.ViewHolder holder = rowsView.findContainingViewHolder(focused);
            int row = holder == null ? 0 : holder.getBindingAdapterPosition();
            if (direction == View.FOCUS_UP) {
                if (row <= 0) return heroItem != null ? play : null;   // no hero: up to the bar
                return shelves.move(focused, row - 1, -1);
            }
            if (direction == View.FOCUS_DOWN) {
                if (row >= adapter.getItemCount() - 1) return focused;
                return shelves.move(focused, row + 1, 1);
            }
            if (proposed != null && holder != null && Root.inside(proposed, holder.itemView)) return proposed;
            return direction == View.FOCUS_LEFT ? null : focused;
        }
        if (Root.inside(focused, buttons)) {
            if (direction == View.FOCUS_DOWN) {
                View card = shelves.cardIn(0, -1);
                return card != null ? card : focused;
            }
            if (direction == View.FOCUS_UP) return focused;
            if (direction == View.FOCUS_LEFT) return Root.inside(proposed, buttons) ? proposed : null;
            if (direction == View.FOCUS_RIGHT) return Root.inside(proposed, buttons) ? proposed : focused;
        }
        return proposed;
    }

    // ---- shelves ----

    private final class ShelfAdapter extends RecyclerView.Adapter<ShelfAdapter.Holder> {
        List<Shelf> shelves = new ArrayList<>();

        final class Holder extends RecyclerView.ViewHolder {
            final TextView title, count;
            final RecyclerView list;
            final Cards.Adapter cards;
            Shelf shelf;

            Holder(View v, Cards.Shape shape) {
                super(v);
                title = v.findViewById(R.id.row_title);
                count = v.findViewById(R.id.row_count);
                list = v.findViewById(R.id.row_list);
                list.setLayoutManager(new LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false));
                if (shape == Cards.Shape.POSTER) list.setRecycledViewPool(pool);
                list.setItemAnimator(null);
                cards = new Cards.Adapter(shape, new Cards.Listener() {
                    @Override
                    public void focused(Item item) {
                        if (shelf == null) return;
                        positions.put(shelf.key, cards.lastPosition());
                        cardFocused(shelf, item);
                    }

                    @Override
                    public void clicked(Item item, int position) {
                        open(item);
                    }
                });
                if (shape == Cards.Shape.POSTER) cards.bare();
                list.setAdapter(cards);
            }
        }

        @SuppressWarnings("NotifyDataSetChanged") // the whole list changes
        void set(List<Shelf> list) {
            shelves = list;
            notifyDataSetChanged();
        }

        @Override
        public int getItemViewType(int position) {
            return shelves.get(position).shape.ordinal();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int type) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
            Cards.Shape shape = Cards.Shape.values()[type];
            if (shape != Cards.Shape.POSTER) {
                v.getLayoutParams().height = activity.getResources().getDimensionPixelSize(R.dimen.low_row_height);
            }
            return new Holder(v, shape);
        }

        @Override
        public void onBindViewHolder(Holder h, int position) {
            Shelf s = shelves.get(position);
            h.shelf = s;
            h.title.setText(s.title);
            h.count.setText("");
            h.cards.set(s.items, -1);
            Integer left = positions.get(s.key);
            ((LinearLayoutManager) h.list.getLayoutManager()).scrollToPositionWithOffset(left == null ? 0 : left, 0);
        }

        @Override
        public int getItemCount() {
            return shelves.size();
        }
    }
}
