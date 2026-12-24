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
        setBackground(ground(c, 12));
        setForeground(Edge.onFocus(c, 12));

        icon = new ImageView(c);
        LayoutParams ip = new LayoutParams(Vision.px(c, 20), Vision.px(c, 20));
        ip.setMarginEnd(Vision.px(c, 14));
        addView(icon, ip);
        icon(iconRes);

        names = new LinearLayout(c);
        names.setOrientation(VERTICAL);
        title = Vision.text(c, name, Vision.BODY, Vision.IVORY, true);
        names.addView(title);
        hint = Vision.wrap(Vision.text(c, explanation, Vision.LABEL, Vision.IVORY_2, false), 2);
        hint.setPadding(0, Vision.px(c, 2), 0, 0);
        names.addView(hint);
        hint(explanation);
        addView(names, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        value = Vision.text(c, now, Vision.SMALL, Vision.IVORY_2, false);
        value.setGravity(Gravity.END);
        value.setMaxWidth(Vision.px(c, 230));
        LayoutParams vp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vp.setMarginStart(Vision.px(c, 12));
        addView(value, vp);
    }

    static StateListDrawable ground(Context c, float radius) {
        GradientDrawable on = new GradientDrawable();
        on.setColor(0x24F6F4EF);
        on.setCornerRadius(radius * Vision.dp(c));
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, on);
        s.addState(new int[]{android.R.attr.state_selected}, Edge.glass(c, radius, 0x14F6F4EF));
        s.addState(new int[0], new ColorDrawable(0));
        return s;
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
            icon.setImageTintList(ColorStateList.valueOf(Vision.IVORY));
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
