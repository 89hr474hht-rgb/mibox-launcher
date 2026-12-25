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
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What Accueil, Films and Séries have in common. From top to bottom: a line of shortcuts that is always there, one
 * title (its picture fills the page) with what can be done with it, then the modules, each a shelf of cards in a
 * shape of its own ({@link CardView.Shape}).
 *
 * <p>Two states. At rest the title has its buttons. Once the remote is in the modules they rise over the buttons'
 * place, and the title, the line under it and the summary tell about the focused card. Nothing moves by itself.
 *
 * <p>The modules are worked out on another thread ({@link Hub}) and put on screen in one go. Texts sit in boxes of a
 * fixed size, so following the focus never lays the page out again. Main thread only.
 */
abstract class HubPage {
    static final int SHELF = 30;
    private static final long SPOT_DELAY_MS = 140, PICTURE_DELAY_MS = 380, INFO_DELAY_MS = 520;
    private static final long RISE_MS = 260;

    enum Kind { RESUME, NOW, TOP, NEW, GENRES, SAVED, BEST, DECADES, UHD, GROUP }

    /** A module: a shelf of titles, or of tiles. */
    static final class Row {
        final Kind kind;
        final String title;
        final CardView.Shape shape;
        /** Null for a group that is read when it comes on screen (a panel that refuses its whole list). */
        List<Item> items;
        List<Hub.Tile> tiles;
        Xtream.Category category;
        /** How many titles "Tout voir" opens, -1 without that card. */
        int total = -1;

        Row(Kind kind, String title, CardView.Shape shape, List<Item> items) {
            this.kind = kind;
            this.title = title;
            this.shape = shape;
            this.items = items;
        }

        static Row tiles(Kind kind, String title, List<Hub.Tile> tiles) {
            Row r = new Row(kind, title, CardView.Shape.TILE, null);
            r.tiles = tiles;
            return r;
        }

        static Row group(Xtream.Category c, String title, List<Item> items, int total) {
            Row r = new Row(Kind.GROUP, title, CardView.Shape.POSTER, items);
            r.category = c;
            r.total = total;
            return r;
        }

        String key() {
            return kind == Kind.GROUP ? "g:" + category.id : kind.name();
        }

        /** The same cards: only what is written on them can have changed. */
        boolean same(Row o) {
            if (kind != o.kind || !title.equals(o.title) || total != o.total || tiles != null) return false;
            if (items == null || o.items == null || items.size() != o.items.size()) return false;
            for (int i = 0; i < items.size(); i++) if (items.get(i) != o.items.get(i)) return false;
            return true;
        }
    }

    final MainActivity activity;
    final View root;
    final LinearLayout top;
    Xtream api;
    /** The title shown at rest. */
    Item heroItem;
    private final Backdrop backdrop;
    private final View content, hero, buttons, star, statusBox;
    private final TextView label, badge, title, meta, plot, play, status;
    final TextView retry, surprise;
    private final RecyclerView rowsView;
    private final LinearLayoutManager rowsLayout;
    private final RowAdapter rows = new RowAdapter();
    private final RecyclerView.RecycledViewPool pool = new RecyclerView.RecycledViewPool();
    /** Where each module was left, so coming back to it lands on the same card. */
    private final Map<String, Integer> positions = new HashMap<>();
    private final ShelfNavigator shelves;
    /** How far under their highest place the modules rest while the title has its buttons. */
    private final float rest;
    /** The remote is in the modules. */
    private boolean browsing;
    private Item spot;
    /** The remote's presses counted when the page was entered empty; -1 when it was not. */
    private int enteredAt = -1;
    private final Runnable spotNow = () -> {
        if (browsing && spot != null) fill(spot);
    };
    private final Runnable pictureNow = () -> picture(spot);
    private final Runnable infoNow = () -> info(spot);

    HubPage(MainActivity activity, View root, int heroTopDp) {
        this.activity = activity;
        this.root = root;
        backdrop = root.findViewById(R.id.backdrop);
        content = root.findViewById(R.id.hub_content);
        top = root.findViewById(R.id.hub_top);
        hero = root.findViewById(R.id.hub_hero);
        buttons = root.findViewById(R.id.hub_buttons);
        label = root.findViewById(R.id.hub_label);
        badge = root.findViewById(R.id.hub_badge);
        title = root.findViewById(R.id.hub_title);
        meta = root.findViewById(R.id.hub_meta);
        plot = root.findViewById(R.id.hub_plot);
        play = root.findViewById(R.id.hub_play);
        star = root.findViewById(R.id.hub_star);
        surprise = root.findViewById(R.id.hub_surprise);
        status = root.findViewById(R.id.hub_status);
        statusBox = root.findViewById(R.id.hub_status_box);
        retry = root.findViewById(R.id.hub_retry);
        rowsView = root.findViewById(R.id.hub_rows);
        View info = root.findViewById(R.id.hub_info);

        ((ViewGroup.MarginLayoutParams) hero.getLayoutParams()).topMargin = Ui.dp(activity, heroTopDp);
        // The modules rise up to the foot of the texts, and rest under the buttons.
        int screen = activity.getResources().getDisplayMetrics().heightPixels;
        rowsView.getLayoutParams().height = screen - Ui.dp(activity, heroTopDp + 146);
        rest = Ui.dp(activity, 60);
        rowsLayout = ShelfNavigator.layout(activity);
        rowsView.setLayoutManager(rowsLayout);
        rowsView.setAdapter(rows);
        rowsView.setItemAnimator(null);
        rowsView.setTranslationY(rest);
        shelves = new ShelfNavigator(rowsView, rowsLayout, positions, h -> {
            Row r = ((RowAdapter.Holder) h).row;
            return r == null ? null : r.key();
        });
        shelves.setBase(rest);

        play.setOnClickListener(v -> {
            if (heroItem != null) play(heroItem);
        });
        info.setOnClickListener(v -> {
            if (heroItem != null) open(heroItem);
        });
        Focus.lift(play);
        Focus.lift(info);
        Focus.lift(star);
        Focus.lift(surprise);
        Focus.lift(retry);
        Ui.anchorLeft(play);
        Stars.bind(activity, star, () -> heroItem, this::starred);
        buttons.setVisibility(View.INVISIBLE);
        // Faded without a layer of their own: nothing in them overlaps.
        buttons.forceHasOverlappingRendering(false);
    }

    // ---- for the pages ----

    /** The page is shown: brings it up to date if anything changed since. */
    abstract void show(Xtream api);

    /** Favoris changed under this page's star. */
    abstract void starred();

    /** The shortcut that stands for the module the remote is in; row: null at rest. */
    void rowShown(Row row) {
    }

    /** A module's "Tout voir". */
    void more(Row row) {
    }

    void tile(Row row, Hub.Tile tile, String name) {
    }

    /** The section was asked for but there is nothing to show yet, or it could not be read. */
    void status(String text, boolean canRetry) {
        status.setText(text);
        statusBox.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        retry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        hero.setVisibility(text.isEmpty() ? View.VISIBLE : View.INVISIBLE);
        if (canRetry && activity.showing(this) && !activity.inBar()) retry.requestFocus();
    }

    boolean empty() {
        return rows.getItemCount() == 0;
    }

    /** Puts the modules on screen, and the title when it is another one; the focus stays on the module it was in. */
    void put(List<Row> list, Item title, String label, boolean resume) {
        status(list.isEmpty() && title == null ? activity.getString(R.string.empty) : "", false);
        rows.set(list);
        // The same title from a list read since says more about itself: shown again too.
        boolean other = heroItem != title;
        heroItem = title;
        heroLabel = label;
        heroResume = resume;
        if (!browsing && (other || this.title.length() == 0)) rest();
        // Entered while it was still empty and not touched since: the focus goes where it would have gone.
        if (enteredAt >= 0) {
            View f = activity.getCurrentFocus();
            if (enteredAt == activity.presses() && activity.showing(this) && heroItem != null
                    && (f == null || Root.inside(f, top))) play.requestFocus();
            enteredAt = -1;
        }
    }

    private String heroLabel = "";
    private boolean heroResume;

    /** Another title on the page, chosen here ("Surprise"). */
    void hero(Item i, String label) {
        heroItem = i;
        heroLabel = label;
        heroResume = false;
        rest();
    }

    // ---- the title ----

    /** The page's own title, with its buttons. */
    private void rest() {
        Item i = heroItem;
        buttons.setVisibility(i == null ? View.INVISIBLE : View.VISIBLE);
        label.setText(i == null ? "" : heroLabel);
        if (i == null) {
            title.setText("");
            meta.setText("");
            plot.setText("");
            badge.setVisibility(View.GONE);
            backdrop.clear();
            return;
        }
        boolean started = heroResume || Watched.of(activity, History.get(activity), i).part > 0;
        play.setText(started ? R.string.hero_resume : R.string.hero_play);
        Stars.show(star, i);
        fill(i);
        badge(i);
        picture(i);
        info(i);
    }

    /** The name, the line under it and the summary, from what is known now (a film's sheet comes later). */
    private void fill(Item i) {
        boolean live = i.kind == Item.Kind.LIVE;
        title.setText(live ? LivePage.display(activity, i) : i.title);
        Xtream.VodInfo vi = i.kind == Item.Kind.MOVIE ? Details.cached(i.id) : null;
        String genre = vi != null && !vi.genre.isEmpty() ? vi.genre : i.genre;
        int year = i.year != 0 ? i.year : vi != null ? vi.year : 0;
        float rating = i.rating > 0 ? i.rating : vi != null ? vi.rating : 0;
        String length = vi != null && vi.seconds > 0 ? Players.duration(vi.seconds * 1000L) : "";
        String left = Watched.of(activity, History.get(activity), i).text;
        meta.setText(Ui.meta(kind(i), year > 0 ? String.valueOf(year) : "", length, Smart.firstGenre(genre),
                Ui.rating(rating), live ? "" : i.tag, left));
        plot.setText(vi != null && !vi.plot.isEmpty() ? vi.plot : i.plot);
    }

    /** What sort of title it is, where a page mixes them. */
    String kind(Item i) {
        return "";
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
            Item showing = browsing ? spot : heroItem;
            if (showing != null && showing.kind == i.kind && showing.id.equals(i.id)) {
                fill(i);
                picture(i);
            }
        });
    }

    /** How recent it is ("Ajouté il y a 3 jours", for a series when it last changed), up to a month. */
    private void badge(Item i) {
        long days = i.added <= 0 || heroResume ? -1 : (System.currentTimeMillis() / 1000 - i.added) / 86_400;
        if (days < 0 || days > 30) {
            badge.setVisibility(View.GONE);
            return;
        }
        int n = (int) days;
        boolean film = i.kind == Item.Kind.MOVIE;
        badge.setText(n == 0 ? activity.getString(film ? R.string.badge_added_today : R.string.badge_updated_today)
                : n == 1 ? activity.getString(film ? R.string.badge_added_yesterday : R.string.badge_updated_yesterday)
                : activity.getResources().getQuantityString(film ? R.plurals.badge_added_days : R.plurals.badge_updated_days, n, n));
        badge.setVisibility(View.VISIBLE);
    }

    // ---- the two states ----

    private void browse(boolean on) {
        if (on == browsing) return;
        browsing = on;
        float y = on ? 0 : rest;
        shelves.setBase(y);
        rowsView.animate().cancel();
        buttons.animate().cancel();
        if (Motion.on()) {
            rowsView.animate().translationY(y).setDuration(RISE_MS).setInterpolator(Motion.ENTER).start();
            buttons.animate().alpha(on ? 0f : 1f).setDuration(Motion.SHORT).start();
        } else {
            rowsView.setTranslationY(y);
            buttons.setAlpha(on ? 0f : 1f);
        }
        if (on) {
            badge.setVisibility(View.GONE);
            return;
        }
        forgetSpot();
        spot = null;
        rowsLayout.scrollToPositionWithOffset(0, 0);
        rowShown(null);
        rest();
    }

    private void forgetSpot() {
        root.removeCallbacks(spotNow);
        root.removeCallbacks(pictureNow);
        root.removeCallbacks(infoNow);
    }

    /** A card got the focus: the page follows a moment later, its picture later still (fast scrolling stays light). */
    private void focused(Row row, Item item, String name, String line) {
        browse(true);
        forgetSpot();
        spot = item;
        label.setText(row.title);
        rowShown(row);
        if (item == null) {
            title.setText(name);
            meta.setText(line);
            plot.setText("");
            return;
        }
        root.postDelayed(spotNow, SPOT_DELAY_MS);
        root.postDelayed(pictureNow, PICTURE_DELAY_MS);
        root.postDelayed(infoNow, INFO_DELAY_MS);
    }

    /** The focus moved somewhere on this page. */
    void focusChanged(View now) {
        if (!Root.inside(now, rowsView)) browse(false);
    }

    /** The page comes in: what is on it rises a little; its background is there at once. */
    void arrive() {
        content.animate().cancel();
        if (!Motion.on()) return;
        content.setTranslationY(Ui.dp(activity, 16));
        content.animate().translationY(0).setDuration(RISE_MS).setInterpolator(Motion.ENTER).start();
    }

    // ---- opening ----

    void open(Item i) {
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
        if (retry.getVisibility() == View.VISIBLE && statusBox.getVisibility() == View.VISIBLE) return retry;
        if (heroItem != null) return play;
        if (empty()) enteredAt = activity.presses();
        return shortcut();
    }

    /** The shortcut in use, else the first one. */
    private View shortcut() {
        for (int i = 0; i < top.getChildCount(); i++) if (top.getChildAt(i).isActivated()) return top.getChildAt(i);
        return top.getChildAt(0);
    }

    /** True while the focus is above the modules. */
    boolean atTop(View focused) {
        return !Root.inside(focused, rowsView);
    }

    /** Straight to a module; false when it is not there. */
    boolean jump(Kind kind) {
        for (int i = 0; i < rows.list.size(); i++) {
            if (rows.list.get(i).kind != kind) continue;
            browse(true);
            shelves.jump(i);
            return true;
        }
        return false;
    }

    private View firstCard() {
        View card = shelves.cardIn(0, -1);
        return card;
    }

    /** Where an arrow goes inside the page; null hands it to the main screen (Left: the rail; else nothing moves). */
    View route(View focused, int direction, View proposed) {
        if (Root.inside(focused, rowsView)) {
            RecyclerView.ViewHolder holder = rowsView.findContainingViewHolder(focused);
            int row = holder == null ? 0 : holder.getBindingAdapterPosition();
            if (direction == View.FOCUS_UP) {
                if (row > 0) return shelves.move(focused, row - 1, -1);
                return heroItem != null ? play : shortcut();
            }
            if (direction == View.FOCUS_DOWN) {
                return row >= rows.getItemCount() - 1 ? focused : shelves.move(focused, row + 1, 1);
            }
            // Left and Right stay in the module.
            if (proposed != null && holder != null && Root.inside(proposed, holder.itemView)) return proposed;
            return direction == View.FOCUS_LEFT ? null : focused;
        }
        boolean above = Root.inside(focused, top);
        View line = above ? top : buttons;
        if (!above && !Root.inside(focused, buttons)) return direction == View.FOCUS_UP ? shortcut() : focused;
        switch (direction) {
            case View.FOCUS_UP:
                return above ? focused : shortcut();
            case View.FOCUS_DOWN:
                if (above && heroItem != null) return play;
                if (above && retry.isShown()) return retry;
                View card = firstCard();
                return card != null ? card : focused;
            case View.FOCUS_LEFT:
                return proposed != null && Root.inside(proposed, line) ? proposed : null;
            default:
                return proposed != null && Root.inside(proposed, line) ? proposed : focused;
        }
    }

    /** A minute went by: the programmes on now. */
    void tick() {
        for (int i = 0; i < rowsView.getChildCount(); i++) {
            RowAdapter.Holder h = (RowAdapter.Holder) rowsView.getChildViewHolder(rowsView.getChildAt(i));
            if (h.cards != null) h.cards.tick();
        }
    }

    // ---- modules ----

    private final class RowAdapter extends RecyclerView.Adapter<RowAdapter.Holder> {
        List<Row> list = new ArrayList<>();

        final class Holder extends RecyclerView.ViewHolder {
            final TextView title, count;
            final RecyclerView cardsView;
            /** One or the other: titles or tiles. */
            final Cards.Adapter cards;
            final Cards.TileAdapter tiles;
            Row row;

            Holder(View v, CardView.Shape shape) {
                super(v);
                title = v.findViewById(R.id.row_title);
                count = v.findViewById(R.id.row_count);
                cardsView = v.findViewById(R.id.row_list);
                LinearLayoutManager line = new LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false);
                line.setInitialPrefetchItemCount(7);
                cardsView.setLayoutManager(line);
                cardsView.setRecycledViewPool(pool);
                cardsView.setItemAnimator(null);
                cardsView.setHasFixedSize(true);
                if (shape == CardView.Shape.TILE) {
                    cards = null;
                    tiles = new Cards.TileAdapter(new Cards.TileAdapter.Listener() {
                        @Override
                        public void focused(Hub.Tile tile, String name) {
                            if (row == null) return;
                            positions.put(row.key(), tiles().lastPosition());
                            HubPage.this.focused(row, null, name,
                                    activity.getResources().getQuantityString(R.plurals.count_titles, tile.count, tile.count));
                        }

                        @Override
                        public void clicked(Hub.Tile tile, String name) {
                            if (row != null) tile(row, tile, name);
                        }
                    });
                    cardsView.setAdapter(tiles);
                    return;
                }
                tiles = null;
                cards = new Cards.Adapter(shape, new Cards.Listener() {
                    @Override
                    public void focused(Item item) {
                        if (row == null) return;
                        positions.put(row.key(), cards().lastPosition());
                        HubPage.this.focused(row, item, activity.getString(R.string.row_more), "");
                    }

                    @Override
                    public void clicked(Item item, int position) {
                        open(item);
                    }

                    @Override
                    public void more() {
                        if (row != null) HubPage.this.more(row);
                    }
                });
                cardsView.setAdapter(cards);
            }

            private Cards.Adapter cards() {
                return cards;
            }

            private Cards.TileAdapter tiles() {
                return tiles;
            }
        }

        /**
         * Another set of modules. When they are the same ones, only those whose titles changed are drawn again. If the
         * remote was in one of them it stays there, on the card it had.
         */
        @SuppressWarnings("NotifyDataSetChanged") // when the modules are others
        void set(List<Row> next) {
            List<Row> before = list;
            View f = activity.getCurrentFocus();
            RecyclerView.ViewHolder in = f != null && Root.inside(f, rowsView) ? rowsView.findContainingViewHolder(f) : null;
            String at = in == null || ((Holder) in).row == null ? null : ((Holder) in).row.key();
            boolean sameRows = before.size() == next.size() && !next.isEmpty();
            for (int i = 0; sameRows && i < next.size(); i++) sameRows = before.get(i).key().equals(next.get(i).key());
            if (at != null) hold();
            list = next;
            if (sameRows) {
                // Reprendre and Direct are always drawn again: how far, and what is on, went on.
                for (int i = 0; i < next.size(); i++) {
                    Kind k = next.get(i).kind;
                    if (k == Kind.RESUME || k == Kind.NOW || !next.get(i).same(before.get(i))) notifyItemChanged(i);
                }
            } else {
                notifyDataSetChanged();
                if (at == null) rowsLayout.scrollToPositionWithOffset(0, 0);
            }
            if (at == null) return;
            int row = 0;
            for (int i = 0; i < next.size(); i++) if (next.get(i).key().equals(at)) row = i;
            if (next.isEmpty()) top.getChildAt(0).requestFocus();
            else shelves.jump(row);
        }

        /** The list itself takes the focus while its cards change, so it does not fall to whatever comes first. */
        private void hold() {
            int was = rowsView.getDescendantFocusability();
            rowsView.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            rowsView.requestFocus();
            rowsView.setDescendantFocusability(was);
        }

        @Override
        public int getItemViewType(int position) {
            return list.get(position).shape.ordinal();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int type) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
            CardView.Shape shape = CardView.Shape.values()[type];
            v.getLayoutParams().height = Ui.dp(activity, 28 + 9 + shape.full() + 11);
            return new Holder(v, shape);
        }

        @Override
        public void onBindViewHolder(Holder h, int position) {
            Row r = list.get(position);
            h.row = r;
            h.title.setText(r.title);
            h.count.setText(r.kind == Kind.GROUP && r.total > 0 ? String.format(Locale.FRANCE, "%d", r.total) : "");
            if (h.tiles != null) {
                h.tiles.set(r.tiles, r.kind == Kind.DECADES);
            } else if (r.items == null) {
                h.cards.set(new ArrayList<>(), -1);
                h.count.setText(R.string.row_loading);
                fetch(r);
                return;
            } else {
                h.cards.ratings(r.kind == Kind.BEST || r.kind == Kind.TOP);
                h.cards.guide(r.kind == Kind.NOW ? api : null);
                h.cards.set(r.items, r.total);
            }
            Integer left = positions.get(r.key());
            ((LinearLayoutManager) h.cardsView.getLayoutManager()).scrollToPositionWithOffset(left == null ? 0 : left, 0);
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        void changed(Row r) {
            int p = list.indexOf(r);
            if (p >= 0) notifyItemChanged(p);
        }
    }

    /** Reads a group that was not read with the others; then {@link #fetched}. */
    void fetch(Row r) {
    }

    void fetched(Row r) {
        rows.changed(r);
    }
}
