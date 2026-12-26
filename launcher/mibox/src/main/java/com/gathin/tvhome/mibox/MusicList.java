package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.gathin.launchos.design.Motion;

import java.util.ArrayList;
import java.util.List;

/**
 * Every list of the music screens: headings, pictures side by side, tracks one under the other, or a view of the page's
 * own. Only what is on screen exists, so a drive of thousands of tracks opens as fast as one of ten. The remote's place
 * is kept by what is under it, not by its number, and stays when the list is read again.
 */
@SuppressLint("ViewConstructor")
final class MusicList extends RecyclerView {
    private static final int HEAD = 0, CARD = 1, TRACK = 2, OWN = 3, ROUND = 10;

    static final class Item {
        private final int kind;
        final String id;
        private String text, sub;
        private MusicLibrary.Collection collection;
        private MusicLibrary.Track track;
        private int number;
        private boolean round;
        private View view;
        private Runnable click, hold;

        private Item(int kind, String id) {
            this.kind = kind;
            this.id = id;
        }

        static Item head(String text) {
            Item i = new Item(HEAD, "head:" + text);
            i.text = text;
            return i;
        }

        /** {@code part}: which part of the page it stands in, since a collection can stand in two. */
        static Item card(String part, MusicLibrary.Collection c, String sub, boolean round, Runnable click, Runnable hold) {
            Item i = new Item(CARD, part + ":" + c.key);
            i.collection = c;
            i.text = c.name;
            i.sub = sub;
            i.round = round;
            i.click = click;
            i.hold = hold;
            return i;
        }

        /** {@code number}: its number in front, or 0 for its picture. */
        static Item track(MusicLibrary.Track t, int number, String sub, Runnable click, Runnable hold) {
            Item i = new Item(TRACK, "track:" + t.uri);
            i.track = t;
            i.text = t.title;
            i.number = number;
            i.sub = sub;
            i.click = click;
            i.hold = hold;
            return i;
        }

        static Item view(String id, View v) {
            Item i = new Item(OWN, "view:" + id);
            i.view = v;
            return i;
        }
    }

    private final MusicPlayer player;
    private final MusicLibrary library;
    private final GridLayoutManager lines;
    private final int side;
    private List<Item> items = new ArrayList<>();
    private String last, wanted;
    /** What {@link #warm} still has to make: rows, pictures, round pictures. About a screen of each. */
    private int rows = 14, cards = 8, rounds = 15;

    /** The lines put aside when a page changes, enough for a whole screen of any of them. The lists of a screen share it. */
    static RecycledViewPool pool() {
        RecycledViewPool p = new RecycledViewPool();
        p.setMaxRecycledViews(TRACK, 24);
        p.setMaxRecycledViews(CARD, 20);
        p.setMaxRecycledViews(ROUND, 20);
        return p;
    }

    /** {@code sideDp}: the page's margin on both sides, inside the list so that nothing is cut off there. */
    MusicList(Context c, int columns, float sideDp, MusicPlayer player, MusicLibrary library, RecycledViewPool pool) {
        super(c);
        setRecycledViewPool(pool);
        this.player = player;
        this.library = library;
        side = Vision.px(c, sideDp - 9);
        setPadding(side, Vision.px(c, 14), side, Vision.px(c, 40));
        setClipToPadding(false);
        setClipChildren(false);   // the ring and its halo go past their line; the list itself is what cuts
        setItemAnimator(null);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setFocusable(false);
        setHasFixedSize(true);
        lines = new GridLayoutManager(c, columns) {
            /** The line chosen stands a third down; a line of pictures under its heading. */
            @Override
            public boolean requestChildRectangleOnScreen(@NonNull RecyclerView p, @NonNull View child, @NonNull Rect r, boolean now, boolean seen) {
                int kind = items.get(getPosition(child)).kind;
                int want = kind == CARD ? Vision.px(c, 62) : kind == TRACK ? Math.round(getHeight() * 0.36f) : getPaddingTop();
                int by = child.getTop() - want;
                if (by == 0) return false;
                if (now || !Vision.moves(c)) p.scrollBy(0, by);
                else p.smoothScrollBy(0, by, Motion.ENTER, 300);
                return true;
            }

            /** One line more than is seen, on both sides: its pictures are there before the remote is. */
            @Override
            protected void calculateExtraLayoutSpace(@NonNull State s, @NonNull int[] extra) {
                extra[0] = Vision.px(c, 120);
                extra[1] = Vision.px(c, 240);
            }

            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }
        };
        lines.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int at) {
                return items.get(at).kind == CARD ? 1 : columns;
            }
        });
        setLayoutManager(lines);
        adapter = new Lines(columns);
        setAdapter(adapter);
    }

    private final Lines adapter;

    @SuppressLint("NotifyDataSetChanged") // ids are stable: what stays keeps its view and the remote's place
    void set(List<Item> now) {
        items = now;
        adapter.notifyDataSetChanged();
    }

    /** Another page of the same list: from its top, with nothing remembered. */
    void start(List<Item> now) {
        last = null;
        stopScroll();
        set(now);
        scrollToPosition(0);
    }

    /** Something here can take the remote. */
    boolean open() {
        for (Item i : items) if (i.click != null || i.kind == OWN && i.view.hasFocusable()) return true;
        return false;
    }

    /** What plays, and the hearts, on the lines already there. */
    void refresh() {
        for (int i = 0; i < getChildCount(); i++) {
            ViewHolder h = getChildViewHolder(getChildAt(i));
            if (h instanceof TrackHolder) ((TrackHolder) h).state();
        }
    }

    /**
     * Makes the lines of the pages not opened yet, one at a time while nothing moves, so that the first way into a tab
     * only has to fill them.
     */
    void warm() {
        removeCallbacks(warm);
        postDelayed(warm, 500);
    }

    private final Runnable warm = new Runnable() {
        @Override
        public void run() {
            if (!isAttachedToWindow() || rows + cards + rounds == 0) return;
            if (getScrollState() == SCROLL_STATE_IDLE && getAlpha() == 1 && getWidth() > 0) {
                int kind = rows > 0 ? TRACK : rounds > 0 ? ROUND : CARD;
                if (kind == TRACK) rows--;
                else if (kind == ROUND) rounds--;
                else cards--;
                getRecycledViewPool().putRecycledView(adapter.createViewHolder(MusicList.this, kind));
            }
            postDelayed(this, 34);
        }
    };

    void rest() {
        removeCallbacks(warm);
    }

    // ---- the remote ----

    /** Back to the line last chosen, else to the first; waits for the lines when they are not laid out yet. */
    void into() {
        into(last);
    }

    void into(String id) {
        wanted = id == null ? "" : id;
        if (!isLayoutRequested() && getChildCount() > 0 && !hasPendingAdapterUpdates()) settle();
        else post(this::settle);
    }

    private void settle() {
        if (wanted == null || getVisibility() != VISIBLE) return;
        int at = -1;
        for (int i = 0; i < items.size() && at < 0; i++) if (items.get(i).id.equals(wanted)) at = i;
        if (at >= 0) {
            ViewHolder h = findViewHolderForAdapterPosition(at);
            if (h == null) {
                lines.scrollToPositionWithOffset(at, Math.round(getHeight() * 0.3f));
                String id = wanted;
                post(() -> {
                    if (id.equals(wanted)) {
                        ViewHolder late = findViewHolderForAdapterPosition(find(id));
                        wanted = null;
                        if (late != null) late.itemView.requestFocus();
                    }
                });
                return;
            }
            wanted = null;
            h.itemView.requestFocus();
            return;
        }
        for (int i = 0; i < getChildCount(); i++) {
            if (getChildAt(i).hasFocusable()) {
                wanted = null;
                getChildAt(i).requestFocus();
                return;
            }
        }
        if (getChildCount() > 0 || items.isEmpty()) wanted = null;   // nothing here takes the remote
    }

    private int find(String id) {
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(id)) return i;
        return -1;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        setClipBounds(new Rect(0, 0, w, h));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (wanted != null) post(this::settle);
    }

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        int at = getChildAdapterPosition(child);
        if (at >= 0 && at < items.size()) last = items.get(at).id;
    }

    /** What the remote would reach that way without leaving the line it is on, or null. */
    View beside(int way) {
        View f = findFocus();
        if (f == null) return null;
        View n = FocusFinder.getInstance().findNextFocus(this, f, way);
        if (n == null) return null;
        int[] a = new int[2], b = new int[2];
        f.getLocationInWindow(a);
        n.getLocationInWindow(b);
        return Math.abs(a[1] + f.getHeight() / 2 - b[1] - n.getHeight() / 2) < Math.max(f.getHeight(), n.getHeight()) / 2 ? n : null;
    }

    /** Nothing above the line chosen (or under it) that can be. */
    boolean atEnd(int way) {
        View f = findFocus();
        return f != null && !hasPendingAdapterUpdates() && FocusFinder.getInstance().findNextFocus(this, f, way) == null
                && (!canScrollVertically(way == FOCUS_UP ? -1 : 1) || way == FOCUS_UP && noneBefore(f));
    }

    private boolean noneBefore(View f) {
        View v = findContainingItemView(f);
        int at = v == null ? -1 : getChildAdapterPosition(v);
        for (int i = 0; i < at; i++) if (items.get(i).click != null || items.get(i).kind == OWN && items.get(i).view.hasFocusable()) return false;
        return at >= 0;
    }

    // ---- the lines ----

    private static LinearLayout.LayoutParams wide(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MusicUi.FILL, MusicUi.WRAP);
        p.topMargin = margin;
        return p;
    }

    private final class Lines extends Adapter<ViewHolder> {
        private final int columns;

        Lines(int columns) {
            this.columns = columns;
            setHasStableIds(true);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public int getItemViewType(int at) {
            Item i = items.get(at);
            return i.kind == CARD && i.round ? ROUND : i.kind;
        }

        @Override
        public long getItemId(int at) {
            long h = 0xcbf29ce484222325L;
            String id = items.get(at).id;
            for (int i = 0; i < id.length(); i++) h = (h ^ id.charAt(i)) * 0x100000001b3L;
            return h == NO_ID ? 0 : h;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int kind) {
            Context c = getContext();
            if (kind == TRACK) return new TrackHolder(c);
            if (kind == CARD || kind == ROUND) return new CardHolder(c, (MusicList.this.getWidth() - 2 * side) / columns - 2 * Vision.px(c, 9), kind == ROUND);
            FrameLayout f = new FrameLayout(c);
            f.setLayoutParams(new RecyclerView.LayoutParams(MusicUi.FILL, MusicUi.WRAP));
            f.setClipChildren(false);
            f.setClipToPadding(false);
            if (kind == HEAD) {
                TextView t = Vision.text(c, "", Vision.HEADING, Vision.IVORY, true);
                t.setPadding(Vision.px(c, 9), Vision.px(c, 14), 0, Vision.px(c, 12));
                f.addView(t);
            }
            return new ViewHolder(f) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int at) {
            Item i = items.get(at);
            if (h instanceof TrackHolder) {
                ((TrackHolder) h).show(i);
            } else if (h instanceof CardHolder) {
                ((CardHolder) h).show(i);
            } else if (i.kind == HEAD) {
                ((TextView) ((FrameLayout) h.itemView).getChildAt(0)).setText(Vision.french(i.text));
            } else {
                FrameLayout f = (FrameLayout) h.itemView;
                if (i.view.getParent() == f) return;
                if (i.view.getParent() != null) ((ViewGroup) i.view.getParent()).removeView(i.view);
                f.removeAllViews();
                f.addView(i.view, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.WRAP));
            }
        }
    }

    private static void actions(View v, Item i) {
        v.setOnClickListener(x -> i.click.run());
        v.setOnLongClickListener(i.hold == null ? null : x -> {
            i.hold.run();
            return true;
        });
        v.setLongClickable(i.hold != null);
        v.setContentDescription(i.sub == null || i.sub.isEmpty() ? i.text : i.text + ", " + i.sub);
    }

    private static final class CardHolder extends ViewHolder {
        private final CoverView cover;
        private final TextView name, sub;
        private Bitmap picture;

        CardHolder(Context c, int width, boolean round) {
            super(new LinearLayout(c));
            LinearLayout v = (LinearLayout) itemView;
            v.setOrientation(LinearLayout.VERTICAL);
            v.setClipChildren(false);
            v.setClipToPadding(false);
            v.setFocusable(true);
            v.setClickable(true);
            v.forceHasOverlappingRendering(false);
            int in = Vision.px(c, 9);
            v.setPadding(in, 0, in, Vision.px(c, 20));
            v.setLayoutParams(new RecyclerView.LayoutParams(MusicUi.FILL, MusicUi.WRAP));
            float dp = Vision.dp(c), corner = round ? width / 2f / dp : 14;
            FrameLayout frame = new FrameLayout(c);
            Edge halo = new Edge(c, corner, 5).only(true), ring = new Edge(c, corner, 5).only(false);
            halo.setAlpha(0);
            ring.setAlpha(0);
            frame.setBackground(halo);
            frame.setForeground(ring);
            cover = new CoverView(c, corner);
            // The halo takes its colour from the picture only once it shows.
            Runnable tone = () -> {
                if (picture != null) halo.tone(MusicArt.tone(picture, "", name().getText().toString()));
                picture = null;
            };
            cover.tell(b -> {
                picture = b;
                if (itemView.isFocused()) tone.run();
            });
            frame.addView(cover, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.FILL));
            v.addView(frame, new LinearLayout.LayoutParams(MusicUi.FILL, width));
            name = Vision.text(c, "", Vision.BODY, Vision.IVORY, true);
            sub = Vision.text(c, "", Vision.SMALL, Vision.IVORY_3, false);
            if (round) {
                name.setGravity(Gravity.CENTER);
                sub.setGravity(Gravity.CENTER);
            }
            v.addView(name, wide(Vision.px(c, 14)));
            v.addView(sub, wide(Vision.px(c, 3)));
            v.setOnFocusChangeListener((x, f) -> {
                if (f) tone.run();
                halo.setAlpha(f ? 255 : 0);
                ring.setAlpha(f ? 255 : 0);
                Vision.lift(frame, f, 1.05f);
            });
        }

        private TextView name() {
            return name;
        }

        void show(Item i) {
            name.setText(i.text);
            sub.setText(i.sub);
            cover.show(i.collection);
            actions(itemView, i);
        }
    }

    private final class TrackHolder extends ViewHolder {
        private final TextView number, title, sub, length;
        private final CoverView cover;
        private final EqualizerView bars;
        private final View veil;
        private final ImageView heart;
        private Item item;

        TrackHolder(Context c) {
            super(new LinearLayout(c));
            LinearLayout v = (LinearLayout) itemView;
            v.setGravity(Gravity.CENTER_VERTICAL);
            v.setFocusable(true);
            v.setClickable(true);
            v.setBackground(Row.ground(c, 14));
            v.setPadding(Vision.px(c, 9), 0, Vision.px(c, 16), 0);
            v.setLayoutParams(new RecyclerView.LayoutParams(MusicUi.FILL, Vision.px(c, 54)));
            FrameLayout lead = new FrameLayout(c);
            lead.setDuplicateParentStateEnabled(true);
            number = Vision.text(c, "", Vision.BODY, Vision.IVORY_3, false);
            number.setGravity(Gravity.CENTER);
            number.setFontFeatureSettings("tnum");
            ink(number, Vision.IVORY_3);
            lead.addView(number, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.WRAP, Gravity.CENTER));
            cover = new CoverView(c, 8).small();
            lead.addView(cover, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.FILL));
            veil = new View(c);
            veil.setBackground(Edge.glass(c, 8, 0xB3000000));
            lead.addView(veil, new FrameLayout.LayoutParams(MusicUi.FILL, MusicUi.FILL));
            bars = new EqualizerView(c);
            lead.addView(bars, new FrameLayout.LayoutParams(Vision.px(c, 18), Vision.px(c, 15), Gravity.CENTER));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Vision.px(c, 42), Vision.px(c, 42));
            lp.setMarginEnd(Vision.px(c, 14));
            v.addView(lead, lp);
            LinearLayout names = new LinearLayout(c);
            names.setOrientation(LinearLayout.VERTICAL);
            names.setDuplicateParentStateEnabled(true);
            title = Vision.text(c, "", Vision.BODY, Vision.IVORY, true);
            ink(title, Vision.IVORY);
            sub = Vision.text(c, "", Vision.SMALL, Vision.IVORY_3, false);
            ink(sub, Vision.IVORY_3);
            names.addView(title);
            names.addView(sub, wide(Vision.px(c, 2)));
            v.addView(names, new LinearLayout.LayoutParams(0, MusicUi.WRAP, 1));
            heart = new ImageView(c);
            heart.setImageResource(R.drawable.mibox_ic_heart);
            heart.setDuplicateParentStateEnabled(true);
            heart.setImageTintList(Row.ink(Vision.IVORY_2));
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Vision.px(c, 16), Vision.px(c, 16));
            hp.setMarginStart(Vision.px(c, 14));
            v.addView(heart, hp);
            length = Vision.text(c, "", Vision.SMALL, Vision.IVORY_3, false);
            length.setFontFeatureSettings("tnum");
            length.setGravity(Gravity.END);
            length.setMinWidth(Vision.px(c, 52));
            ink(length, Vision.IVORY_3);
            v.addView(length);
            v.setOnFocusChangeListener((x, f) -> color());
        }

        private void ink(TextView t, int rest) {
            t.setDuplicateParentStateEnabled(true);
            t.setTextColor(Row.ink(rest));
        }

        void show(Item i) {
            item = i;
            title.setText(i.text);
            sub.setText(i.sub);
            sub.setVisibility(i.sub == null || i.sub.isEmpty() ? GONE : VISIBLE);
            length.setText(i.track.durationMs > 0 ? MusicUi.clock(i.track.durationMs) : "");
            cover.setVisibility(i.number == 0 ? VISIBLE : GONE);
            if (i.number == 0) cover.show(i.track);
            else number.setText(String.valueOf(i.number));
            actions(itemView, i);
            state();
        }

        void state() {
            boolean now = item.track.equals(player.track());
            number.setVisibility(item.number != 0 && !now ? VISIBLE : GONE);
            veil.setVisibility(item.number == 0 && now ? VISIBLE : GONE);
            bars.setVisibility(now ? VISIBLE : GONE);
            bars.setPlaying(now && player.isPlaying());
            heart.setVisibility(library.isFavorite(item.track) ? VISIBLE : GONE);
            itemView.setSelected(now);
            color();
        }

        private void color() {
            bars.setColor(itemView.isFocused() && item.number != 0 ? 0xFF101216 : Vision.accent(getContext()));
        }
    }
}
