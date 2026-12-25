package com.gathin.tvhome.mibox;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One line of a Vision panel: an icon, a name with an optional explanation, and the value on the right. */
final class Row extends LinearLayout {
    private final TextView title, value, hint;
    private final ImageView icon;
    private final LinearLayout names;

    Row(Context c, int iconRes, CharSequence name, CharSequence explanation, CharSequence now) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int pad = Vision.px(c, 14);
        setPadding(pad, Vision.px(c, 8), pad, Vision.px(c, 8));
        setMinimumHeight(Vision.px(c, 48));
        setFocusable(true);
        setClickable(true);
        setBackground(ground(c, 14));

        icon = new ImageView(c);
        LayoutParams ip = new LayoutParams(Vision.px(c, 20), Vision.px(c, 20));
        ip.setMarginEnd(Vision.px(c, 14));
        addView(icon, ip);
        icon(iconRes);

        names = new LinearLayout(c);
        names.setOrientation(VERTICAL);
        title = lit(Vision.text(c, name, Vision.BODY, Vision.IVORY, true), Vision.IVORY);
        if (UiFonts.medium(c) != null) title.setTypeface(UiFonts.medium(c));
        names.addView(title);
        names.setDuplicateParentStateEnabled(true);
        hint = Vision.wrap(Vision.text(c, explanation, Vision.LABEL, Vision.IVORY_2, false), 2);
        lit(hint, Vision.IVORY_3);
        hint.setPadding(0, Vision.px(c, 2), 0, 0);
        names.addView(hint);
        hint(explanation);
        addView(names, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        value = Vision.text(c, now, Vision.SMALL, Vision.IVORY_2, false);
        lit(value, Vision.IVORY_2);
        value.setGravity(Gravity.END);
        value.setMaxWidth(Vision.px(c, 230));
        LayoutParams vp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vp.setMarginStart(Vision.px(c, 12));
        addView(value, vp);
    }

    /** Every line, button and name of Vision answers the remote the same way: ivory, its text dark. */
    static StateListDrawable ground(Context c, float radius) {
        StateListDrawable s = new StateListDrawable();
        s.setExitFadeDuration(120);
        s.addState(new int[]{android.R.attr.state_focused}, flat(c, radius, Vision.IVORY));
        s.addState(new int[]{android.R.attr.state_selected}, flat(c, radius, 0x1FFFFFFF));
        s.addState(new int[0], new ColorDrawable(0));
        return s;
    }

    private static GradientDrawable flat(Context c, float radius, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * Vision.dp(c));
        return g;
    }

    /** A colour at rest, and the dark one of the ivory line. */
    static ColorStateList ink(int rest) {
        int alpha = Math.max(0xB3, rest >>> 24);
        return new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{alpha << 24 | 0x101216, rest});
    }

    private static TextView lit(TextView t, int rest) {
        t.setDuplicateParentStateEnabled(true);
        t.setTextColor(ink(rest));
        return t;
    }

    /** On or off, shown as a switch in place of words. */
    Row toggle(boolean on) {
        if (toggle == null) {
            toggle = new Toggle(getContext());
            LayoutParams p = new LayoutParams(Vision.px(getContext(), 42), Vision.px(getContext(), 24));
            p.setMarginStart(Vision.px(getContext(), 12));
            addView(toggle, p);
            value.setVisibility(View.GONE);
        }
        toggle.set(on);
        return this;
    }

    private Toggle toggle;

    private static final class Toggle extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private float at = -1;
        private android.animation.ValueAnimator move;

        Toggle(Context c) {
            super(c);
            setDuplicateParentStateEnabled(true);
        }

        void set(boolean on) {
            float to = on ? 1 : 0;
            setContentDescription(on ? "Activé" : "Désactivé");
            if (move != null) move.cancel();
            if (at < 0 || !isShown() || !Vision.moves(getContext())) {
                at = to;
                invalidate();
                return;
            }
            move = android.animation.ValueAnimator.ofFloat(at, to).setDuration(200);
            move.setInterpolator(com.gathin.launchos.design.Motion.ENTER);
            move.addUpdateListener(a -> {
                at = (float) a.getAnimatedValue();
                invalidate();
            });
            move.start();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            boolean lit = false;
            for (int s : getDrawableState()) lit |= s == android.R.attr.state_focused;
            float h = getHeight(), r = h / 2, in = 3 * Vision.dp(getContext());
            int ground = lit ? 0xFF101216 : Vision.accent(getContext());
            p.setColor(lit ? 0x40101216 : 0x33FFFFFF);
            c.drawRoundRect(0, 0, getWidth(), h, r, r, p);
            p.setColor(ground);
            p.setAlpha(Math.round(255 * at));
            c.drawRoundRect(0, 0, getWidth(), h, r, r, p);
            p.setColor(lit || at < 0.5f ? Vision.IVORY : 0xFF101216);
            c.drawCircle(r + (getWidth() - h) * at, r, r - in, p);
        }
    }

    Row value(CharSequence s) {
        // Digits of one width where the value moves; the feature also widens a hyphen, so not for words.
        value.setFontFeatureSettings(s != null && s.length() > 0 && Character.isDigit(s.charAt(0)) ? "tnum" : null);
        value.setText(Vision.french(s));
        return this;
    }

    Row name(CharSequence s) {
        title.setText(Vision.french(s));
        return this;
    }

    Row hint(CharSequence s) {
        hint.setText(Vision.french(s));
        hint.setVisibility(s == null || s.length() == 0 ? View.GONE : View.VISIBLE);
        return this;
    }

    Row icon(int res) {
        icon.setVisibility(res == 0 ? View.GONE : View.VISIBLE);
        if (res != 0) {
            icon.setImageResource(res);
            icon.setDuplicateParentStateEnabled(true);
            icon.setImageTintList(ink(Vision.IVORY));
        }
        return this;
    }

    /** Something drawn under the name, inside the line. */
    Row under(View v, float height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Vision.px(getContext(), height));
        p.topMargin = Vision.px(getContext(), 7);
        names.addView(v, p);
        return this;
    }

    /** Information only: the remote passes over it. */
    Row info() {
        setFocusable(false);
        setClickable(false);
        return this;
    }

    Row click(Runnable r) {
        setOnClickListener(v -> r.run());
        return this;
    }

    Row hold(Runnable r) {
        setOnLongClickListener(v -> {
            r.run();
            return true;
        });
        return this;
    }
}
