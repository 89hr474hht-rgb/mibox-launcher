package com.gathin.launchos.tv;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Cards for films, series and channels (rows, grids and search): a poster (or a logo) with its title underneath, a
 * quality tag, and how far a film was watched. A row can end with a "Tout voir" card. Pictures load through
 * {@link Images}. Main thread only.
 * Focused, a card's picture comes forward ({@link Lift}) inside an ivory ring (focus_edge); while it loads, a skeleton
 * holds its place, and without a picture it takes the title's colours ({@link Tint}).
 */
final class Cards {
    enum Shape { POSTER, LOGO, WIDE }

    interface Listener {
        void focused(Item item);

        void clicked(Item item, int position);

        /** The "Tout voir" card at the end of a row. */
        default void more() {
        }
    }

    private Cards() {
    }

    static final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {
        private final Shape shape;
        private final Listener listener;
        private List<Item> items = new ArrayList<>();
        /** How many there are in all when the row ends with "Tout voir"; -1 for no such card. */
        private int moreCount = -1;
        private int position = -1;
        private boolean bare;

        /** Without the names under the posters: the page tells the focused one's already. */
        Adapter bare() {
            bare = true;
            return this;
        }

        Adapter(Shape shape, Listener listener) {
            this.shape = shape;
            this.listener = listener;
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView image;
            final TextView title, initials, badge;
            final View track, bar, skeleton;

            Holder(View v) {
                super(v);
                image = v.findViewById(R.id.image);
                title = v.findViewById(R.id.title);
                initials = v.findViewById(R.id.initials);
                badge = v.findViewById(R.id.badge);
                track = v.findViewById(R.id.track);
                bar = v.findViewById(R.id.bar);
                skeleton = v.findViewById(R.id.skeleton);
                Ui.roundClip(v.findViewById(R.id.clip));
                v.setOnFocusChangeListener((view, focused) -> {
                    Lift.card(view.findViewById(R.id.frame), focused);
                    if (!focused) return;
                    int p = getBindingAdapterPosition();
                    if (p == RecyclerView.NO_POSITION) return;
                    position = p;
                    if (p < items.size()) listener.focused(items.get(p));
                    else listener.focused(null);
                });
            }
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
            return position < items.size() ? 0 : 1;
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int type) {
            int layout = shape == Shape.LOGO ? R.layout.item_card_logo
                    : shape == Shape.WIDE ? R.layout.item_card_wide : R.layout.item_card;
            Holder h = new Holder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
            if (bare) h.title.setVisibility(View.GONE);
            return h;
        }

        @Override
        public void onBindViewHolder(Holder h, int position) {
            View v = h.itemView;
            if (position >= items.size()) {
                h.image.setImageDrawable(null);
                h.image.setTag(R.id.image_url, null);
                h.skeleton.setVisibility(View.GONE);
                h.initials.setBackground(null);
                h.initials.setText(v.getContext().getString(R.string.row_more_count, moreCount));
                h.initials.setVisibility(View.VISIBLE);
                h.title.setText("");
                h.badge.setVisibility(View.GONE);
                h.track.setVisibility(View.GONE);
                v.setOnClickListener(x -> listener.more());
                return;
            }
            Item item = items.get(position);
            String title = item.kind == Item.Kind.LIVE ? LivePage.display(v.getContext(), item) : item.title;
            h.title.setText(title);
            // A wide card has its title inside already.
            h.initials.setText(shape == Shape.WIDE ? "" : title);
            h.initials.setBackground(shape == Shape.LOGO ? null : Tint.card(title));
            int width = shape == Shape.LOGO ? 176 : shape == Shape.WIDE ? 240 : 128;
            Images.load(h.image, shape == Shape.WIDE ? wide(item) : item.image, Ui.dp(v.getContext(), width), h.initials,
                    h.skeleton);
            String badge = item.tag;
            h.badge.setText(badge);
            h.badge.setVisibility(badge.isEmpty() ? View.GONE : View.VISIBLE);
            float progress = progress(v, item);
            h.track.setVisibility(progress > 0 ? View.VISIBLE : View.GONE);
            if (progress > 0) {
                h.bar.setPivotX(0);
                h.bar.setScaleX(progress);
            }
            v.setOnClickListener(x -> listener.clicked(item, h.getBindingAdapterPosition()));
        }

        /** The picture for a wide card: the title's wide one when it is known, else its poster. */
        private static String wide(Item i) {
            Xtream.VodInfo vi = i.kind == Item.Kind.MOVIE ? Details.cached(i.id) : null;
            if (vi != null && !vi.backdrop.isEmpty()) return vi.backdrop;
            return i.backdrop.isEmpty() ? i.image : i.backdrop;
        }

        /** How far it was watched: a film, an episode, or the episode a series was left at. */
        private static float progress(View v, Item item) {
            History hist = item.kind == Item.Kind.LIVE ? null : History.get(v.getContext());
            if (hist == null) return 0;
            String[] last = item.kind == Item.Kind.SERIES ? hist.lastEpisode(item.id) : null;
            if (item.kind == Item.Kind.SERIES && last == null) return 0;
            History.Entry e = last != null ? hist.resumeEntry(Item.Kind.EPISODE, last[0]) : hist.resumeEntry(item.kind, item.id);
            if (e == null || e.duration <= 0) return 0;
            return Math.max(0.04f, Math.min(1f, e.position / (float) e.duration));
        }

        @Override
        public int getItemCount() {
            return items.size() + (moreCount >= 0 ? 1 : 0);
        }
    }
}
