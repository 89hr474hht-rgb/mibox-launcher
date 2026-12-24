package com.gathin.launchos.tv;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

/**
 * The background of a title that has no picture: two deep colours picked from its name, always the same for the same
 * title. Dark enough for the page's text at any place on them.
 */
final class Tint {
    static final int[][] PAIRS = {
            {0xFF24405E, 0xFF0C1420}, {0xFF5A2B3C, 0xFF1A0D14}, {0xFF1F4F47, 0xFF0A1816}, {0xFF5C3A22, 0xFF1B110A},
            {0xFF3B3266, 0xFF110F20}, {0xFF2F4F2C, 0xFF0E180D}, {0xFF54305A, 0xFF180E1A}, {0xFF1F4A5C, 0xFF0A161C}};

    private Tint() {
    }

    /** Pure. */
    static int[] pair(String title) {
        return PAIRS[Math.floorMod(title == null ? 0 : title.hashCode() * 31 >>> 7, PAIRS.length)];
    }

    /** For a card. */
    static Drawable card(String title) {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR, pair(title));
    }

    /** For a whole page: the light comes from the right, the text's side stays dark. */
    static Drawable page(String title) {
        int[] p = pair(title);
        return new GradientDrawable(GradientDrawable.Orientation.TR_BL, new int[]{p[0], p[1], 0xFF000000});
    }
}
