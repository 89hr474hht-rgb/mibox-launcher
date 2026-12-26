package com.gathin.tvhome.mibox;

/**
 * The animated wallpapers' catalogue: every scene of res/raw/vision_scenes.glsl with its own colours, the palettes that
 * can replace them, and the motions that can be laid over any of them. All drawn by the box, no picture inside. Plain
 * Java, tested on the JVM.
 */
final class Scenes {
    static final String NONE = "aucun";
    static final String PALETTE_OWN = "origine", PALETTE_APP = "appli", PALETTE_HOUR = "heure";

    /** Deep, middle, light and highlight colours, as 0xRRGGBB. */
    static final class Palette {
        final String key, name;
        final int[] colors;

        Palette(String key, String name, int... colors) {
            this.key = key;
            this.name = name;
            this.colors = colors;
        }
    }

    static final class Scene {
        /** The setting's value; the shader's block has the same name in capitals. */
        final String key, name, line;
        final int[] colors;
        /** Mostly black: fit for the sleep screen. */
        final boolean dark;

        Scene(String key, String name, String line, boolean dark, int... colors) {
            this.key = key;
            this.name = name;
            this.line = line;
            this.dark = dark;
            this.colors = colors;
        }
    }

    /** Every scene there is, whatever the box. */
    static final Scene[] EVERY = {
            new Scene("prisme", "Prisme", "Un rayon traverse la lentille et se sépare", true, 0x080B12, 0x2E9BFF, 0xFF6A32, 0xFFFDF8),
            new Scene("aurore", "Aurore", "Des voiles de lumière au-dessus des collines", false, 0x071226, 0x18C48C, 0x7A5CFF, 0xEAFFF4),
            new Scene("maree", "Marée", "La lune sur une mer de nuit", false, 0x050D1E, 0x2A5C96, 0x8FCBFF, 0xFFF6E0),
            new Scene("dunes", "Dunes", "Un soleil bas et des crêtes qui glissent", false, 0x140F28, 0x7A3A6A, 0xFF9A6B, 0xFFE6C4),
            new Scene("pinede", "Pinède", "La brume entre les sapins", false, 0x061018, 0x2C6A78, 0xA8D8D0, 0xF4FBF2),
            new Scene("soie", "Soie", "Des plis lents, bleus et cuivrés", false, 0x0A1020, 0x2563D8, 0xFF8A5C, 0xFFF4E6),
            new Scene("encre", "Encre", "Une goutte de couleur dans l’eau", false, 0x05080F, 0x1F5FD0, 0xFF5A7A, 0xFFF0E0),
            new Scene("nebuleuse", "Nébuleuse", "Des nuages d’étoiles", false, 0x0A0820, 0x5A34D6, 0xFF6F91, 0xFFE9D2),
            new Scene("orbite", "Orbite", "Une planète et ses anneaux", true, 0x06080F, 0x9A4A28, 0xFFB07A, 0xFFF0DC),
            new Scene("ville", "Ville", "Des fenêtres allumées et des lumières floues", false, 0x080C1C, 0x2C4AA8, 0xFF9A5C, 0xFFE9C8),
            new Scene("braises", "Braises", "Un feu qui s’éteint doucement", false, 0x140806, 0xA02C10, 0xFF7A2E, 0xFFE3B0),
            new Scene("lignes", "Lignes", "Des lignes lentes sur noir pur", true, 0x05070C, 0x2E9BFF, 0xFF8A5C, 0xFFFFFF),
            new Scene("bulles", "Bulles", "Des anneaux de verre qui se croisent", true, 0x070A10, 0x2E9BFF, 0xFF8A5C, 0xFFFAF0),
    };

    /** The scenes this box offers: the settings, the gallery and the rotation only know these. */
    static final Scene[] ALL = offered(Light.ON);

    static Scene[] offered(boolean light) {
        if (!light) return EVERY;
        Scene[] few = new Scene[Light.SCENES.length];
        for (int i = 0; i < few.length; i++) for (Scene s : EVERY) if (s.key.equals(Light.SCENES[i])) few[i] = s;
        return few;
    }

    static final Palette[] PALETTES = {
            new Palette("froid", "Froid", 0x0A1424, 0x1E5FB8, 0x8FCBFF, 0xF6F4EF),
            new Palette("chaud", "Chaud", 0x1C0C0A, 0xB8401E, 0xFF9A6B, 0xFFF0DC),
            new Palette("emeraude", "Émeraude", 0x04161A, 0x0E7A68, 0x6FF0B4, 0xEAFFF4),
            new Palette("violet", "Violet", 0x120A28, 0x5B35C8, 0xC89BFF, 0xF8EFFF),
            new Palette("rose", "Rose", 0x1E0A18, 0xB02E6E, 0xFF9BC4, 0xFFF0F6),
            new Palette("or", "Or", 0x161006, 0x8A5A14, 0xFFCB6B, 0xFFF6DC),
            new Palette("mono", "Noir et blanc", 0x0B0C0E, 0x4A4E56, 0xB4B9C2, 0xFFFFFF),
    };

    /** The motions laid over a scene, in the order of the shader's fx uniform. */
    static final String[] EFFECTS = {"aucune", "poussiere", "neige", "lucioles", "pluie", "filantes"};

    private Scenes() {
    }

    static Scene find(String key) {
        for (Scene s : ALL) if (s.key.equals(key)) return s;
        return null;
    }

    static int effect(String key) {
        for (int i = 0; i < EFFECTS.length; i++) if (EFFECTS[i].equals(key)) return i;
        return 0;
    }

    /**
     * The four colours to draw a scene with. {@code app} is the focused app's colour (0 when there is none) and
     * {@code hour} the time of day, for the two palettes that follow something.
     */
    static int[] colors(Scene s, String palette, int app, int hour) {
        if (PALETTE_APP.equals(palette)) return app == 0 ? s.colors : around(app);
        if (PALETTE_HOUR.equals(palette)) return named(hour >= 7 && hour < 12 ? "froid" : hour >= 12 && hour < 18 ? "or"
                : hour >= 18 && hour < 22 ? "chaud" : "violet");
        for (Palette p : PALETTES) if (p.key.equals(palette)) return p.colors;
        return s.colors;
    }

    private static int[] named(String key) {
        for (Palette p : PALETTES) if (p.key.equals(key)) return p.colors;
        throw new IllegalArgumentException(key);
    }

    /** Four colours around one: its own hue deep and middle, a neighbour for the light, near white on top. */
    static int[] around(int rgb) {
        int max = Math.max((rgb >> 16) & 0xFF, Math.max((rgb >> 8) & 0xFF, rgb & 0xFF));
        float bright = max == 0 ? 1f : 255f / max;
        int full = max == 0 ? 0x808080 : GlowColors.shift(rgb, 0, bright);
        return new int[]{mix(0x05070C, full, 0.10f), GlowColors.shift(full, -14, 0.72f),
                mix(GlowColors.shift(full, 26, 1f), 0xFFFFFF, 0.22f), mix(full, 0xFFFFFF, 0.88f)};
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }

    /**
     * The scene to show: the chosen one, or another each day or each hour among all of them, starting from it.
     * {@code day} counts days, so midnight changes it once.
     */
    static String turn(String chosen, String rotation, long day, int hour) {
        if (NONE.equals(chosen) || "fixe".equals(rotation)) return chosen;
        int from = 0;
        for (int i = 0; i < ALL.length; i++) if (ALL[i].key.equals(chosen)) from = i;
        long step = "heure".equals(rotation) ? day * 24 + hour : day;
        return ALL[(int) ((from + step) % ALL.length)].key;
    }
}
