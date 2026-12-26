package com.gathin.tvhome.mibox;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

import com.gathin.launchos.design.Motion;

import java.util.ArrayList;
import java.util.List;

/**
 * LaunchOS Vision's settings and look: every {@link Option}, by family, kept in a preference file of its own beside
 * the older ones, and the few colours the Vision screens are drawn with.
 */
final class Vision {
    static final String PREFS = "vision";

    static final int BLACK = 0xFF000000, GLASS = 0xFF0B0D10, IVORY = 0xFFF6F4EF, IVORY_2 = 0xB8F6F4EF, IVORY_3 = 0x99F6F4EF;
    static final int COLD = 0xFF8FCBFF, COLD_DEEP = 0xFF2E9BFF, WARM = 0xFFFF9A6B, WARM_DEEP = 0xFFFF6A32;

    // Home
    static final Option HOME = Option.choice("home", "Accueil", "L’accueil classique reste disponible à tout moment.", "vision",
            "vision", "Vision", "classique", "Classique");
    static final Option ACCENT = Option.choice("accent", "Accent", "La couleur des repères et des jauges.", "froid",
            "froid", "Bleu froid", "chaud", "Orange chaud", "ivoire", "Ivoire");
    static final Option TEXT = Option.choice("text_size", "Taille du texte", "Pour l’accueil et le centre de contrôle.", "normal",
            "normal", "Normale", "grand", "Grande");
    static final Option CLOCK = Option.choice("clock_look", "Horloge", "En haut à gauche de l’accueil.", "grande",
            "grande", "Grande", "petite", "Discrète", "aucune", "Masquée");
    static final Option FACE = Option.choice("clock_face", "Police de l’heure", "Pour l’accueil et l’écran de veille.", "moderne",
            "moderne", "Simple", "fine", "Fine", "large", "Large", "compacte", "Compacte");
    static final Option RESUME = Option.toggle("resume_card", "Carte Reprendre", "Le film ou l’épisode en cours dans LaunchOS TV.", true);
    static final Option CAP_NET = Option.toggle("capsule_network", "Réseau en haut", "Dans la barre haute. Le nom du Wi-Fi n’est jamais affiché.", true);
    static final Option CAP_AUDIO = Option.toggle("capsule_audio", "Sortie du son en haut", "Montre où part le son, dans la barre haute.", true);
    static final Option TAB = Option.choice("first_tab", "Onglet d’ouverture", "Celui qui s’affiche en revenant à l’accueil.", "favoris",
            "favoris", "Favoris", "recentes", "Récentes", "video", "Vidéo", "musique", "Musique", "toutes", "Toutes");

    // Motion
    static final Option MOTION = Option.choice("motion", "Animations", "Android peut aussi les couper pour toute la box.", Light.ON ? "reduites" : "completes",
            "completes", "Complètes", "reduites", "Réduites", "aucune", "Aucune");
    static final Option FOCUS = Option.choice("focus_size", "Agrandissement au focus", "La carte choisie grandit un peu.", "9",
            "5", "Léger", "9", "Normal", "12", "Marqué");

    // Wallpapers
    static final Option SCENE = scenes();
    static final Option PALETTE = palettes();
    static final Option EFFECT = Option.choice("scene_effect", "Animation ajoutée", "Se pose par-dessus n’importe quel thème.", "aucune",
            "aucune", "Aucune", "poussiere", "Poussière d’or", "neige", "Neige", "lucioles", "Lucioles", "pluie", "Pluie", "filantes", "Étoiles filantes");
    static final Option SPEED = Option.choice("scene_speed", "Mouvement", "Fixe ne calcule plus rien une fois l’image posée.", "lent",
            "fixe", "Fixe", "lent", "Lent", "normal", "Normal", "vif", "Vif");
    static final Option LIGHT = Option.choice("scene_light", "Luminosité du fond", "Un voile sombre protège toujours le texte.", "normal",
            "discret", "Discrète", "normal", "Normale", "clair", "Lumineuse");
    static final Option TURN = Option.choice("scene_turn", "Changer de thème", "Passe au thème suivant tout seul.", "fixe",
            "fixe", "Jamais", "jour", "Chaque jour", "heure", "Chaque heure");

    // Sound
    static final Option BAR = Option.toggle("bar", "Barre de volume LaunchOS", "Pour le son de la box et de l’enceinte. Le son de la TV garde la barre de la TV.", !Light.ON);
    static final Option BAR_COVER = Option.toggle("bar_cover", "Remplacer la barre d’Android", "La barre LaunchOS se pose à droite, exactement par-dessus celle d’Android.", true);
    static final Option BAR_STYLE = Option.choice("bar_style", "Style", "Le mode cinéma prend toujours Filet.", "epure",
            "epure", "Épure", "colonne", "Colonne", "filet", "Filet", "chiffre", "Chiffre");
    static final Option BAR_PLACE = Option.choice("bar_place", "Position", "Sert quand la barre d’Android n’est pas remplacée.", "hautdroite",
            "haut", "En haut au centre", "droite", "À droite", "gauche", "À gauche", "hautdroite", "En haut à droite", "hautgauche", "En haut à gauche", "bas", "En bas");
    static final Option BAR_SIZE = Option.choice("bar_size", "Taille", null, "moyenne",
            "petite", "Petite", "moyenne", "Moyenne", "grande", "Grande");
    static final Option BAR_ALPHA = Option.choice("bar_alpha", "Opacité", "Assez opaque pour rester lisible sur une image claire.", "92",
            "70", "70 %", "82", "82 %", "92", "92 %", "100", "100 %");
    static final Option BAR_MOVE = Option.choice("bar_move", "Entrée et sortie", null, "glisser",
            "glisser", "Glisser et se fondre", "fondu", "Fondu", "zoom", "Grandir");
    static final Option BAR_TIME = Option.choice("bar_time", "Durée d’affichage", "Sert quand la barre d’Android n’est pas remplacée.", "2500",
            "1500", "1,5 s", "2500", "2,5 s", "4000", "4 s");
    static final Option BAR_NAME = Option.toggle("bar_name", "Nom de l’enceinte", "Dans la barre, quand le son part en Bluetooth.", true);
    static final Option BAR_TICK = Option.toggle("bar_tick", "Son à chaque cran", "Un tic discret.", false);
    static final Option NIGHT = Option.toggle("night_cap", "Plafond de nuit", "Trois appuis de suite sur + le lèvent jusqu’au matin.", false);
    static final Option NIGHT_LEVEL = Option.choice("night_level", "Niveau maximal la nuit", "Part du volume total.", "40",
            "20", "20 %", "30", "30 %", "40", "40 %", "50", "50 %", "60", "60 %");
    static final Option NIGHT_FROM = Option.choice("night_from", "Début de la nuit", null, "22", "20", "20 h", "21", "21 h", "22", "22 h", "23", "23 h");
    static final Option NIGHT_TO = Option.choice("night_to", "Fin de la nuit", null, "7", "6", "6 h", "7", "7 h", "8", "8 h", "9", "9 h");

    // Sleep screen, start-up
    static final Option AMBIENT = ambient(Light.ON);
    static final Option FADE = Option.toggle("timer_fade", "Fondu avant la veille", "La minuterie baisse le son pendant les 30 dernières secondes.", true);
    static final Option START_ANIM = Option.toggle("start_anim", "Animation d’ouverture", "Après un vrai redémarrage. Une touche la passe.", true);
    static final Option START_SOUND = Option.toggle("start_sound", "Son d’ouverture", "Muet entre 22 h et 7 h.", true);
    static final Option START_VOLUME = Option.choice("start_volume", "Volume du son d’ouverture", null, "50",
            "25", "Faible", "50", "Moyen", "80", "Fort");

    static final Option PROFILE = Option.choice("profile", "Profil", "Équilibré est le réglage d’origine.", "equilibre",
            "performance", "Performance", "equilibre", "Équilibré", "cinematique", "Cinématique");

    static final Option[] LOOK = {CLOCK, FACE, TAB, RESUME, TEXT, ACCENT, CAP_NET, CAP_AUDIO, HOME};
    static final Option[] MOTIONS = {MOTION, FOCUS};
    static final Option[] SCENES = Light.ON ? new Option[]{SCENE, LIGHT, TURN} : new Option[]{SCENE, PALETTE, EFFECT, SPEED, LIGHT, TURN};
    static final Option[] SOUND = {BAR, BAR_COVER, BAR_STYLE, BAR_PLACE, BAR_SIZE, BAR_ALPHA, BAR_MOVE, BAR_TIME, BAR_NAME, BAR_TICK};
    static final Option[] NIGHTS = {NIGHT, NIGHT_LEVEL, NIGHT_FROM, NIGHT_TO};
    static final Option[] SLEEP = {AMBIENT, FADE};
    static final Option[] START = {START_ANIM, START_SOUND, START_VOLUME};
    /** What to spend on the wallpaper: the light edition spends nothing, whatever this says. */
    static final Option[] PERF = Light.ON ? new Option[0] : new Option[]{PROFILE};

    private Vision() {
    }

    private static Option scenes() {
        String[] p = new String[(Scenes.ALL.length + 1) * 2];
        p[0] = Scenes.NONE;
        p[1] = "Noir pur";
        for (int i = 0; i < Scenes.ALL.length; i++) {
            p[2 * i + 2] = Scenes.ALL[i].key;
            p[2 * i + 3] = Scenes.ALL[i].name;
        }
        return Option.choice("scene", "Thème", Light.ON ? "Trois fonds fixes, choisis pour cette box." : "Treize fonds dessinés par LaunchOS.", "prisme", p);
    }

    static Option ambient(boolean light) {
        String label = "Ambiance", hint = "Presque tout reste noir, et rien ne garde sa place : parfait pour un écran OLED.";
        if (light) return Option.choice("ambient", label, hint, "horloge", "horloge", "Horloge seule", "noir", "Noir pur", "lecture", "En lecture");
        return Option.choice("ambient", label, hint, "vision",
                "vision", "Mon fond d’écran", "horloge", "Horloge seule", "noir", "Noir pur", "lecture", "En lecture", "lignes", "Lignes", "bulles", "Verre liquide",
                "particules", "Particules", "cinema", "Cinéma");
    }

    private static Option palettes() {
        String[] p = new String[(Scenes.PALETTES.length + 3) * 2];
        p[0] = Scenes.PALETTE_OWN;
        p[1] = "Du thème";
        p[2] = Scenes.PALETTE_APP;
        p[3] = "De l’appli choisie";
        p[4] = Scenes.PALETTE_HOUR;
        p[5] = "Selon l’heure";
        for (int i = 0; i < Scenes.PALETTES.length; i++) {
            p[2 * i + 6] = Scenes.PALETTES[i].key;
            p[2 * i + 7] = Scenes.PALETTES[i].name;
        }
        return Option.choice("scene_palette", "Couleurs", "Le fond glisse d’une couleur à l’autre.", Scenes.PALETTE_OWN, p);
    }

    static List<Option> all() {
        List<Option> out = new ArrayList<>();
        for (Option[] f : new Option[][]{LOOK, MOTIONS, {SCENE, PALETTE, EFFECT, SPEED, LIGHT, TURN}, SOUND, NIGHTS, SLEEP, START, {PROFILE}}) out.addAll(java.util.Arrays.asList(f));
        return out;
    }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The value as chosen, whatever cinema mode does with it: what the settings page shows. */
    static String stored(Context c, Option o) {
        try {
            return o.valid(prefs(c).getString(o.key, null));
        } catch (ClassCastException e) {
            return o.def;
        }
    }

    /** The value in force now. */
    static String get(Context c, Option o) {
        if (cinema(c)) {
            if (o == SCENE) return Scenes.NONE;
            if (o == BAR_STYLE) return "filet";
            if (o == BAR_TICK) return Option.OFF;
        }
        return stored(c, o);
    }

    private static final String CINEMA = "cinema_mode";

    /** One press before a film: black home, the thin volume bar, nothing that asks for attention. */
    static boolean cinema(Context c) {
        return prefs(c).getBoolean(CINEMA, false);
    }

    static void setCinema(Context c, boolean on) {
        prefs(c).edit().putBoolean(CINEMA, on).apply();
    }

    static boolean on(Context c, Option o) {
        return Option.ON.equals(get(c, o));
    }

    static int number(Context c, Option o) {
        return Integer.parseInt(get(c, o));
    }

    static void set(Context c, Option o, String value) {
        prefs(c).edit().putString(o.key, o.valid(value)).apply();
    }

    static boolean home(Context c) {
        return "vision".equals(get(c, HOME));
    }

    static int accent(Context c) {
        String a = get(c, ACCENT);
        return "chaud".equals(a) ? WARM : "ivoire".equals(a) ? IVORY : COLD;
    }

    static boolean moves(Context c) {
        return Motion.on() && !"aucune".equals(get(c, MOTION));
    }

    static float textScale(Context c) {
        return "grand".equals(get(c, TEXT)) ? 1.15f : 1f;
    }

    static boolean night(int hour, int from, int to) {
        return from > to ? hour >= from || hour < to : hour >= from && hour < to;
    }

    static int hour() {
        return java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
    }

    // ---- the wallpaper as set ----

    /** The scene of this moment: the chosen one, or the one the rotation has come to. */
    static String sceneNow(Context c) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        long day = (now.getTimeInMillis() + now.get(java.util.Calendar.ZONE_OFFSET) + now.get(java.util.Calendar.DST_OFFSET)) / 86_400_000L;
        return Scenes.turn(get(c, SCENE), get(c, TURN), day, now.get(java.util.Calendar.HOUR_OF_DAY));
    }

    static float light(String light) {
        return "discret".equals(light) ? 0.62f : "clair".equals(light) ? 1.2f : 0.9f;
    }

    /** The scene to draw now, or null for plain black. */
    static SceneView.Look look(Context c, int appColor) {
        return look(c, sceneNow(c), get(c, PALETTE), get(c, EFFECT), get(c, SPEED), get(c, LIGHT), appColor);
    }

    static SceneView.Look look(Context c, String scene, String palette, String effect, String speed, String light, int appColor) {
        Scenes.Scene s = Scenes.find(scene);
        if (s == null) return null;
        String profile = get(c, PROFILE);
        float pace = "vif".equals(speed) ? 1.8f : "normal".equals(speed) ? 1f : "lent".equals(speed) ? 0.5f : 0f;
        if ("performance".equals(profile) || !moves(c) || "reduites".equals(get(c, MOTION))) pace = 0f;
        return new SceneView.Look(scene, Scenes.colors(s, palette, appColor, hour()), Scenes.effect(effect), pace, light(light), 30);
    }

    static SceneView sceneView(Context c) {
        boolean full = "cinematique".equals(get(c, PROFILE));
        return new SceneView(c, full ? 960 : 640, full ? 540 : 360);
    }

    // ---- views built in code ----

    static float dp(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    static int px(Context c, float dp) {
        return Math.round(dp * dp(c));
    }

    /** The type scale, that of mibox/design. Only the home's large clock and its small copies are outside it. */
    static final float DISPLAY = 40, TITLE = 28, HEADING = 20, BODY = 16, SMALL = 14, LABEL = 13;

    /** A line of text in the LaunchOS face; never under 13 dp, 26 pixels on a 1080p screen. */
    static TextView text(Context c, CharSequence s, float dp, int color, boolean strong) {
        TextView t = new TextView(c);
        t.setText(french(s));
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, Math.max(LABEL, dp));
        // Large titles want their letters closer, labels a little apart.
        t.setLetterSpacing(dp >= TITLE ? -0.03f : dp >= HEADING ? -0.015f : dp < SMALL ? 0.01f : 0f);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        Typeface face = strong ? UiFonts.semibold(c) : UiFonts.regular(c);
        if (face != null) t.setTypeface(face);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /** Several lines, of even lengths: no last word alone on its line. */
    static TextView wrap(TextView t, int lines) {
        t.setSingleLine(false);
        t.setMaxLines(lines);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    /** French typography: curly apostrophe, and spaces that never leave a sign alone at the start of a line. */
    static CharSequence french(CharSequence s) {
        if (s == null || s.length() == 0) return s;
        return s.toString().replace('\'', '\u2019').replace(" :", "\u00A0:").replace(" ?", "\u202F?").replace(" !", "\u202F!")
                .replace(" ;", "\u202F;").replace(" %", "\u202F%").replace("\u00AB ", "\u00AB\u00A0").replace(" \u00BB", "\u00A0\u00BB");
    }

    /** An icon that makes a small gesture when the remote reaches it (the shared library's), unless motions are off. */
    static com.gathin.launchos.design.LiveIcon icon(Context c) {
        com.gathin.launchos.design.LiveIcon i = new com.gathin.launchos.design.LiveIcon(c);
        i.still(!moves(c) || "reduites".equals(get(c, MOTION)));
        i.setDuplicateParentStateEnabled(true);
        return i;
    }

    /** The focus every Vision card and button shares: a little larger, on a curve any key can interrupt. */
    static void lift(View v, boolean focused, float scale) {
        float s = focused ? scale : 1f;
        if (!moves(v.getContext())) {
            v.animate().cancel();
            v.setScaleX(s);
            v.setScaleY(s);
            return;
        }
        v.animate().scaleX(s).scaleY(s).setDuration(focused ? 240 : 180).setInterpolator(focused ? SPRING : Motion.ENTER).start();
    }

    /** Passes its goal by a hair and settles, in about 220 ms. */
    private static final android.view.animation.Interpolator SPRING = new android.view.animation.PathInterpolator(0.2f, 0.9f, 0.25f, 1.12f);
}
