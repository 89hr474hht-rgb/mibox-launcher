package com.gathin.tvhome.mibox;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The few pieces the music screens are made of, and how they write numbers. */
final class MusicUi {
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT, FILL = ViewGroup.LayoutParams.MATCH_PARENT;

    private MusicUi() {
    }

    /** A button of an icon and a word. */
    static LinearLayout pill(Context c, int icon, String name, Runnable go) {
        LinearLayout b = new LinearLayout(c);
        b.setGravity(Gravity.CENTER);
        int x = Vision.px(c, 16);
        b.setPadding(x, 0, Vision.px(c, 18), 0);
        b.setMinimumHeight(Vision.px(c, 42));
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, flat(c, 21, Vision.IVORY));
        s.addState(new int[0], flat(c, 21, 0x24FFFFFF));
        b.setBackground(s);
        ImageView i = Vision.icon(c);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Vision.px(c, 20), Vision.px(c, 20));
        p.setMarginEnd(Vision.px(c, 9));
        b.addView(i, p);
        TextView t = Vision.text(c, "", Vision.BODY, Vision.IVORY, true);
        t.setDuplicateParentStateEnabled(true);
        t.setTextColor(Row.ink(Vision.IVORY));
        b.addView(t);
        i.setImageTintList(Row.ink(Vision.IVORY));
        press(b, go);
        say(b, icon, name);
        return b;
    }

    /** What a pill says, changed only when it is something else: the icon would start its gesture again. */
    static void say(LinearLayout pill, int icon, String name) {
        TextView t = (TextView) pill.getChildAt(1);
        if (name.contentEquals(t.getText())) return;
        ((ImageView) pill.getChildAt(0)).setImageResource(icon);
        t.setText(name);
        pill.setContentDescription(name);
    }

    private static android.graphics.drawable.GradientDrawable flat(Context c, float round, int color) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(round * Vision.dp(c));
        g.setColor(color);
        return g;
    }

    /** A round button, {@code size} dp across: ivory with the remote on it, its icon in the accent when it is switched on. */
    static FrameLayout round(Context c, int icon, float size, float glyph, String said, Runnable go) {
        FrameLayout b = new FrameLayout(c);
        b.setBackground(Row.ground(c, size / 2));
        ImageView i = Vision.icon(c);
        i.setImageTintList(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {android.R.attr.state_selected}, {}},
                new int[]{0xFF101216, Vision.accent(c), Vision.IVORY}));
        b.addView(i, new FrameLayout.LayoutParams(Vision.px(c, glyph), Vision.px(c, glyph), Gravity.CENTER));
        // Switched on, a dot says so: under the remote the button is ivory whatever its state.
        View dot = new View(c);
        android.graphics.drawable.GradientDrawable d = flat(c, 2, 0);
        d.setColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF101216, Vision.accent(c)}));
        dot.setBackground(d);
        dot.setDuplicateParentStateEnabled(true);
        dot.setVisibility(View.INVISIBLE);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Vision.px(c, 4), Vision.px(c, 4), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = Vision.px(c, 4);
        b.addView(dot, p);
        press(b, go);
        set(b, icon, said);
        return b;
    }

    /** A round button that is switched on or off. */
    static void on(FrameLayout round, boolean on) {
        round.setSelected(on);
        round.getChildAt(1).setVisibility(on ? View.VISIBLE : View.INVISIBLE);
    }

    static void set(FrameLayout round, int icon, String said) {
        if (Integer.valueOf(icon).equals(round.getTag()) && said.contentEquals(round.getContentDescription())) return;
        round.setTag(icon);
        ((ImageView) round.getChildAt(0)).setImageResource(icon);
        round.setContentDescription(said);
    }

    private static void press(View b, Runnable go) {
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnClickListener(v -> go.run());
        b.setOnFocusChangeListener((v, f) -> Vision.lift(v, f, 1.06f));
    }

    static FrameLayout.LayoutParams at(Context c, float x, float y, float w, float h) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w < 0 ? (int) w : Vision.px(c, w), h < 0 ? (int) h : Vision.px(c, h));
        p.leftMargin = Vision.px(c, x);
        p.topMargin = Vision.px(c, y);
        return p;
    }

    static String tracks(int n) {
        return n + (n < 2 ? " titre" : " titres");
    }

    /** "48 min", "1 h 05": how long a collection lasts. */
    static String lasts(long ms) {
        long m = Math.round(ms / 60_000.0);
        return m < 1 ? "" : m < 60 ? m + "\u00A0min" : m / 60 + "\u00A0h\u00A0" + (m % 60 < 10 ? "0" : "") + m % 60;
    }

    /** "1:02:07" or "4:05". */
    static String clock(long ms) {
        long s = Math.max(0, ms) / 1000, h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, sec) : String.format(java.util.Locale.ROOT, "%d:%02d", m, sec);
    }

    static String join(String... parts) {
        StringBuilder out = new StringBuilder();
        for (String p : parts) if (p != null && !p.isEmpty()) out.append(out.length() == 0 ? "" : " · ").append(p);
        return out.toString();
    }

    /** How far the track is: a thin line, thicker and with a knob while the remote is on it. */
    static final class Line extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float share, big;
        private android.animation.ValueAnimator grow;

        Line(Context c) {
            super(c);
        }

        void set(long at, long of) {
            float s = of <= 0 ? 0 : Math.max(0, Math.min(1, at / (float) of));
            if (Math.abs(s - share) * getWidth() < 0.5f && s != 0) return;   // not one pixel further
            share = s;
            invalidate();
        }

        @Override
        protected void onFocusChanged(boolean f, int d, android.graphics.Rect r) {
            super.onFocusChanged(f, d, r);
            if (grow != null) grow.cancel();
            grow = android.animation.ValueAnimator.ofFloat(big, f ? 1 : 0).setDuration(Vision.moves(getContext()) ? 180 : 0);
            grow.addUpdateListener(a -> {
                big = (float) a.getAnimatedValue();
                invalidate();
            });
            grow.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            float dp = Vision.dp(getContext()), h = (3 + 3 * big) * dp, y = getHeight() / 2f, in = 8 * dp * (isFocusable() ? 1 : 0), w = getWidth() - 2 * in;
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(in, y - h / 2, in + w, y + h / 2, h / 2, h / 2, p);
            p.setColor(Vision.IVORY);
            if (share > 0) c.drawRoundRect(in, y - h / 2, in + Math.max(h, w * share), y + h / 2, h / 2, h / 2, p);
            if (big > 0) c.drawCircle(in + w * share, y, 8 * dp * big, p);
        }
    }
}
