package com.gathin.launchos.tv;

import android.app.Activity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.function.Supplier;

/** The star of a film or a series: in Favoris or not, on a round button (its icon) or a pill (icon and word). */
final class Stars {
    private Stars() {
    }

    /** of: the title it stands for now (null: none); after: once it changed. */
    static void bind(Activity a, View star, Supplier<Item> of, Runnable after) {
        star.setOnClickListener(v -> {
            Item i = of.get();
            Saved saved = Saved.get(a);
            if (i == null || saved == null) return;
            saved.toggle(i);
            show(star, i);
            if (after != null) after.run();
        });
        show(star, of.get());
    }

    static void show(View star, Item i) {
        Saved saved = i == null ? null : Saved.get(star.getContext());
        boolean on = saved != null && saved.has(i);
        int icon = on ? R.drawable.ic_star : R.drawable.ic_star_line;
        if (star instanceof ImageView) {
            ((ImageView) star).setImageResource(icon);
        } else {
            ((TextView) star).setText(on ? R.string.saved_on : R.string.saved_add);
            ((TextView) star).setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        }
        star.setContentDescription(star.getContext().getString(on ? R.string.saved_remove_long : R.string.saved_add_long));
    }
}
