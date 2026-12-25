package com.gathin.launchos.tv;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Cards for films, series and channels (shelves, grids and search), each a {@link CardView} in its shelf's shape. A
 * shelf can end with a "Tout voir" card. Main thread only.
 */
final class Cards {
    interface Listener {
        /** item: null for the "Tout voir" card. */
        void focused(Item item);

        void clicked(Item item, int position);

        /** The "Tout voir" card at the end of a row. */
        default void more() {
        }
    }

    private Cards() {
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final CardView card;
        /** The channel whose programme is waited for (shape NOW). */
        String channel;

        Holder(CardView v) {
            super(v);
            card = v;
            int gap = Ui.dp(v.getContext(), 5);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(gap, 0, gap, 0);
            v.setLayoutParams(lp);
        }
    }

    static final class Adapter extends RecyclerView.Adapter<Holder> {
        private final CardView.Shape shape;
        private final Listener listener;
        private List<Item> items = new ArrayList<>();
        /** How many there are in all when the row ends with "Tout voir"; -1 for no such card. */
        private int moreCount = -1;
        private int position = -1;
        /** The rating on each picture (Mieux notés). */
        private boolean ratings;
        /** Asks for what is on now (shape NOW); null leaves the names alone. */
        private Xtream guide;

        Adapter(CardView.Shape shape, Listener listener) {
            this.shape = shape;
            this.listener = listener;
        }

        void ratings(boolean on) {
            ratings = on;
        }

        void guide(Xtream api) {
            guide = api;
        }

        @SuppressWarnings("NotifyDataSetChanged") // the whole list changes
        void set(List<Item> list, int moreCount) {
            items = list == null ? new ArrayList<>() : list;
            this.moreCount = moreCount;
            notifyDataSetChanged();
        }

        List<Item> items() {
            return items;
        }

        /** The card focused last, so a row can be entered where it was left. */
        int lastPosition() {
            return position;
        }

        @Override
        public int getItemViewType(int position) {
            return shape.ordinal();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int type) {
            Holder h = new Holder(new CardView(parent.getContext(), shape));
            h.card.setOnFocusChangeListener((v, focused) -> {
                RecyclerView.Adapter<?> by = h.getBindingAdapter();
                if (focused && by instanceof Adapter) ((Adapter) by).focused(h.getBindingAdapterPosition());
            });
            h.card.setOnClickListener(v -> {
                RecyclerView.Adapter<?> by = h.getBindingAdapter();
                if (by instanceof Adapter) ((Adapter) by).clicked(h.getBindingAdapterPosition());
            });
            return h;
        }

        // Cards are shared between shelves: they ask the shelf they are in now.

        private void focused(int p) {
            if (p == RecyclerView.NO_POSITION) return;
            position = p;
            listener.focused(p < items.size() ? items.get(p) : null);
        }

        private void clicked(int p) {
            if (p == RecyclerView.NO_POSITION) return;
            if (p < items.size()) listener.clicked(items.get(p), p);
            else listener.more();
        }

        @Override
        public void onBindViewHolder(Holder h, int position) {
            CardView card = h.card;
            Context c = card.getContext();
            h.channel = null;
            if (position >= items.size()) {
                card.more(c.getString(R.string.row_more_count, moreCount));
                return;
            }
            Item item = items.get(position);
            boolean live = item.kind == Item.Kind.LIVE;
            card.rank(shape == CardView.Shape.RANK ? position + 1 : 0);
            Watched w = Watched.of(c, History.get(c), item);
            card.texts(live ? LivePage.display(c, item) : item.title, w.text, live ? "" : item.tag,
                    ratings ? Ui.rating(item.rating) : "");
            card.progress(w.part);
            card.picture(shape == CardView.Shape.WIDE ? wide(item) : item.image, shape == CardView.Shape.NOW ? 64 : shape.width);
            if (shape == CardView.Shape.NOW && guide != null) programme(h, item);
        }

        /** What is on that channel, from the guide; asked for only while the card stays on screen. */
        private void programme(Holder h, Item channel) {
            h.channel = channel.id;
            String name = LivePage.display(h.card.getContext(), channel);
            Epg.get(guide, channel.id, new Epg.Callback() {
                @Override
                public void done(Epg.Listing listing) {
                    if (!channel.id.equals(h.channel)) return;
                    long now = System.currentTimeMillis() / 1000;
                    Epg.Programme p = listing.now(now);
                    h.card.texts(name, p == null ? "" : p.title, "", "");
                    h.card.progress(p == null ? 0 : p.progress(now));
                }

                @Override
                public boolean stillWanted() {
                    return channel.id.equals(h.channel);
                }
            });
        }

        /** The time went by: what is on now, again, without touching the rest of the cards. */
        void tick() {
            if (shape == CardView.Shape.NOW && guide != null) notifyItemRangeChanged(0, items.size(), Boolean.TRUE);
        }

        @Override
        public void onBindViewHolder(Holder h, int position, List<Object> payloads) {
            if (payloads.isEmpty() || position >= items.size()) onBindViewHolder(h, position);
            else programme(h, items.get(position));
        }

        @Override
        public void onViewRecycled(Holder h) {
            h.channel = null;
        }

        /** The picture for a wide card: the title's wide one when it is known, else its poster. */
        private static String wide(Item i) {
            Xtream.VodInfo vi = i.kind == Item.Kind.MOVIE ? Details.cached(i.id) : null;
            if (vi != null && !vi.backdrop.isEmpty()) return vi.backdrop;
            return i.backdrop.isEmpty() ? i.image : i.backdrop;
        }

        @Override
        public int getItemCount() {
            return items.size() + (moreCount >= 0 ? 1 : 0);
        }
    }

    /** Genres or decades, each a colour with its name and how many titles it opens. */
    static final class TileAdapter extends RecyclerView.Adapter<Holder> {
        interface Listener {
            void focused(Hub.Tile tile, String name);

            void clicked(Hub.Tile tile, String name);
        }

        private final Listener listener;
        private List<Hub.Tile> tiles = new ArrayList<>();
        private boolean decades;
        private int position = -1;

        TileAdapter(Listener listener) {
            this.listener = listener;
        }

        @SuppressWarnings("NotifyDataSetChanged") // the whole list changes
        void set(List<Hub.Tile> tiles, boolean decades) {
            this.tiles = tiles;
            this.decades = decades;
            notifyDataSetChanged();
        }

        int lastPosition() {
            return position;
        }

        private String name(View v, Hub.Tile t) {
            return decades ? v.getContext().getString(R.string.hub_decade, t.key) : t.key;
        }

        @Override
        public int getItemViewType(int position) {
            return CardView.Shape.TILE.ordinal();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int type) {
            Holder h = new Holder(new CardView(parent.getContext(), CardView.Shape.TILE));
            h.card.setOnFocusChangeListener((v, focused) -> {
                int p = h.getBindingAdapterPosition();
                if (focused && p != RecyclerView.NO_POSITION && h.getBindingAdapter() instanceof TileAdapter) {
                    TileAdapter by = (TileAdapter) h.getBindingAdapter();
                    by.position = p;
                    by.listener.focused(by.tiles.get(p), by.name(v, by.tiles.get(p)));
                }
            });
            h.card.setOnClickListener(v -> {
                int p = h.getBindingAdapterPosition();
                if (p != RecyclerView.NO_POSITION && h.getBindingAdapter() instanceof TileAdapter) {
                    TileAdapter by = (TileAdapter) h.getBindingAdapter();
                    by.listener.clicked(by.tiles.get(p), by.name(v, by.tiles.get(p)));
                }
            });
            return h;
        }

        @Override
        public void onBindViewHolder(Holder h, int position) {
            Hub.Tile t = tiles.get(position);
            h.card.texts(name(h.card, t), h.card.getResources().getQuantityString(R.plurals.count_titles, t.count, t.count),
                    "", "");
            h.card.colours(Hub.colours(decades ? position + 3 : position));
        }

        @Override
        public int getItemCount() {
            return tiles.size();
        }
    }
}
