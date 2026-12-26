package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Typeface;

/**
 * LaunchOS's text face (Manrope, in mibox/app-res/font), looked up by name since the app's R is not visible from this
 * library. Each weight is a font family built once per process. Null when the app does not bundle it (an upstream
 * build): the view keeps Android's font.
 */
final class UiFonts {
    /** By name: a page asks for one per text, and each look-up by name goes through the app's whole table. */
    private static final java.util.Map<String, Typeface> FOUND = new java.util.concurrent.ConcurrentHashMap<>();

    private UiFonts() {
    }

    static Typeface light(Context context) {
        return get(context, "launchos_light");
    }

    static Typeface regular(Context context) {
        return get(context, "launchos_regular");
    }

    static Typeface medium(Context context) {
        return get(context, "launchos_medium");
    }

    static Typeface semibold(Context context) {
        return get(context, "launchos_semibold");
    }

    static Typeface bold(Context context) {
        return get(context, "launchos_bold");
    }

    /** The home's and the sleep screen's figures, in the face chosen in settings (Vision.FACE). */
    static Typeface clock(Context context, String face) {
        int id;
        switch (face) {
            case "fine":
                return light(context);
            case "large":
                id = R.font.mibox_clock_wide;
                break;
            case "compacte":
                id = R.font.mibox_clock_tall;
                break;
            default:
                return semibold(context);
        }
        return font(context, id);
    }

    /** The serif of the word "Vision" in the opening. */
    static Typeface opening(Context context) {
        return font(context, R.font.mibox_clock_signature);
    }

    private static Typeface font(Context context, int id) {
        try {
            return context.getResources().getFont(id);
        } catch (RuntimeException e) {
            Logs.failed("UiFonts.font", e);
            return semibold(context);
        }
    }

    /**
     * Gives every text under root that still has Android's font the LaunchOS face: semibold where the layout asks for
     * bold, regular otherwise. Texts given a face in code keep it.
     */
    static void apply(android.view.View root) {
        Typeface regular = regular(root.getContext()), semibold = semibold(root.getContext());
        if (regular == null) return;
        apply(root, regular, semibold != null ? semibold : regular);
    }

    private static void apply(android.view.View v, Typeface regular, Typeface semibold) {
        if (v instanceof android.widget.TextView) {
            android.widget.TextView t = (android.widget.TextView) v;
            Typeface now = t.getTypeface();
            if (now == null || now == Typeface.DEFAULT || now == Typeface.DEFAULT_BOLD || now == Typeface.SANS_SERIF) {
                t.setTypeface(now != null && now.isBold() ? semibold : regular);
            }
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) apply(g.getChildAt(i), regular, semibold);
        }
    }

    @SuppressWarnings("DiscouragedApi")
    private static Typeface get(Context context, String name) {
        Typeface known = FOUND.get(name);
        if (known != null) return known;
        int id = context.getResources().getIdentifier(name, "font", context.getPackageName());
        if (id == 0) return null;
        try {
            Typeface face = context.getResources().getFont(id);
            FOUND.put(name, face);
            return face;
        } catch (RuntimeException e) {
            Logs.failed("UiFonts.get", e);
            return null;
        }
    }
}
