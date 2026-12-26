package com.gathin.tvhome.mibox;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.view.Choreographer;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntUnaryOperator;

/**
 * The home's row of apps, moved as one thing. A single place, counted in cards and pulled by a spring, says where the
 * selection is; the ring, its halo's colour, the row's slide, each card's size and its name's light are all worked out from
 * it. A key only changes where the spring pulls, so that several presses make one movement instead of several starts.
 */
@SuppressLint("ViewConstructor")
final class Strip extends HorizontalScrollView implements Choreographer.FrameCallback {
    /** How briskly the selection follows the remote, and how briskly the ring comes and goes. No bounce in either. */
    private static final float PULL = 15f, SHOW = 20f;
    /** How much closer the picture comes than its frame. */
    private static final float NEAR = Light.ON ? 1f : 1.05f;

    private final LinearLayout cards;
    private final View halo, ring;
    private final Edge under, over;
    private final int side, card, pitch;
    private final float scale;
    private final IntUnaryOperator tones;
    private float at, speed, on, onSpeed;
    private int to;
    private long before;
    private boolean running;
    private View carried;

    Strip(Context c, LinearLayout cards, int side, int top, int card, int high, int gap, float round, float scale, IntUnaryOperator tones) {
        super(c);
        this.cards = cards;
        this.side = side;
        this.card = card;
        this.pitch = card + gap;
        this.scale = scale;
        this.tones = tones;
        setHorizontalScrollBarEnabled(false);
        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        FrameLayout stage = new FrameLayout(c);
        stage.setClipChildren(false);
        under = new Edge(c, round, 5).only(true);
        over = new Edge(c, round, 5).only(false);
        halo = mark(c, under);
        ring = mark(c, over);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(card, high);
        p.topMargin = top;
        stage.addView(halo, p);
        stage.addView(cards, new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        stage.addView(ring, new FrameLayout.LayoutParams(p));
        addView(stage, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    private static View mark(Context c, Edge e) {
        View v = new View(c);
        v.setBackground(e);
        v.setAlpha(0f);
        // Without this Android fades it in a buffer of its own size, which cuts off what is drawn around it.
        v.forceHasOverlappingRendering(false);
        return v;
    }

    /** Android would bring the focused card into view at once, before the spring has moved at all. */
    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) {
        return 0;
    }

    /** The remote is on this card now. */
    void to(int card) {
        to = card;
        if (on < 0.02f) {   // it comes from another row: nothing to glide from
            at = card;
            speed = 0;
        }
        run();
    }

    /** Straight there: the row has just been filled. */
    void jump(int card) {
        at = to = card;
        speed = 0;
        carried = null;
        place();
        run();
    }

    /** This card goes along with the ring until it lies in its new place. */
    void carry(View v) {
        carried = v;
    }

    /** No card further that way: the row gives a little and comes back. */
    void bump(int way) {
        speed += way * 2.2f;
        run();
    }

    void run() {
        if (running) return;
        running = true;
        before = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Choreographer.getInstance().removeFrameCallback(this);
        running = false;
    }

    /** One step of a spring that never passes its goal, exact whatever the time between two pictures. */
    static float[] spring(float at, float speed, float to, float pull, float dt) {
        float off = at - to, k = (speed + pull * off) * dt, e = (float) Math.exp(-pull * dt);
        return new float[]{to + (off + k) * e, (speed - pull * k) * e};
    }

    @Override
    public void doFrame(long now) {
        running = false;
        float dt = before == 0 ? 1 / 60f : Math.min(0.034f, (now - before) / 1e9f);
        before = now;
        float want = cards.hasFocus() ? 1 : 0;
        if (Vision.moves(getContext())) {
            float[] p = spring(at, speed, to, PULL, dt), s = spring(on, onSpeed, want, SHOW, dt);
            at = p[0];
            speed = p[1];
            on = s[0];
            onSpeed = s[1];
        } else {
            at = to;
            on = want;
            speed = onSpeed = 0;
        }
        boolean still = Math.abs(at - to) < 0.001f && Math.abs(speed) < 0.01f && Math.abs(on - want) < 0.004f;
        if (still) {
            at = to;
            on = want;
            speed = onSpeed = 0;
        }
        place();
        View v = cards.getChildAt(to);
        boolean arriving = v != null && (v.getAlpha() < 1 || v.getTranslationY() != 0);
        if (still && carried != null) {
            carried.setTranslationX(0);
            carried = null;
        }
        if (!still || arriving || getWidth() == 0 || cards.isLayoutRequested()) {
            running = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    /** Puts everything where the selection's place says. */
    private void place() {
        int n = cards.getChildCount(), low = (int) Math.floor(at);
        for (int i = 0; i < n; i++) {
            View v = cards.getChildAt(i);
            if (!(v instanceof LinearLayout)) return;   // "nothing here", in words
            float near = Math.max(0, 1 - Math.abs(i - at));
            near = near * near * (3 - 2 * near) * on;
            LinearLayout box = (LinearLayout) v;
            FrameLayout frame = (FrameLayout) box.getChildAt(0);
            float s = 1 + (scale - 1) * near;
            if (frame.getScaleX() != s) {
                frame.setScaleX(s);
                frame.setScaleY(s);
                View picture = ((FrameLayout) frame.getChildAt(0)).getChildAt(0);
                picture.setScaleX(1 + (NEAR - 1) * near);
                picture.setScaleY(1 + (NEAR - 1) * near);
                box.getChildAt(1).setAlpha(0.62f + 0.38f * near);
            }
            if (v == carried) v.setTranslationX((at - i) * pitch);
        }
        float left = side + at * pitch;
        View under = cards.getChildAt(to);
        // Between two cards the ring fades, so that its line never cuts through a logo.
        float way = at - low, seen = under == null ? 0 : on * under.getAlpha() * (1 - 2.6f * way * (1 - way));
        int tone = Scenes.mix(tones.applyAsInt(low), tones.applyAsInt(low + 1), at - low);
        for (View v : new View[]{halo, ring}) {
            v.setTranslationX(left);
            v.setTranslationY(under == null ? 0 : under.getTranslationY());
            v.setAlpha(seen);
            v.setScaleX(1 + (scale - 1) * on);
            v.setScaleY(1 + (scale - 1) * on);
        }
        this.under.tone(tone);
        int room = 2 * side + n * pitch - (pitch - card) - getWidth();
        scrollTo(Math.round(Math.max(0, Math.min(room, left - (getWidth() - card) / 3f))), 0);
    }
}
