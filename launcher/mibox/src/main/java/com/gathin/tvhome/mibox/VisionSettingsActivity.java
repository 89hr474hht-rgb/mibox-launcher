package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

/**
 * LaunchOS Vision's settings: ten families on the left, from what one sees to what the box is, their settings in the
 * middle, gathered in panels, and on the right what the setting under the remote does, live, with its explanation. OK opens a setting's values and shows each one as the remote passes over it; Back leaves things
 * as they were. Holding OK puts a setting back to its original value.
 */
public final class VisionSettingsActivity extends Activity {
    static final String FAMILY = "family", OPTION = "option";
    static final int HOME = 0, SCENES = 1, SOUND = 2, SLEEP = 3, START = 4, REMOTE = 5, NETWORK = 6, PERF = 7, SYSTEM = 8, SAVED = 9;
    static final String[] FAMILIES = {"Accueil", "Fonds d’écran", "Son et volume", "Écran de veille", "Démarrage",
            "Télécommande", "Connexions", "Performances", "Système", "Sauvegarde"};
    private static final int[] ICONS = {R.drawable.mibox_sym_home, R.drawable.mibox_sym_wallpaper, R.drawable.mibox_ic_bt_speaker, R.drawable.mibox_ic_bedtime,
            R.drawable.mibox_tile_start, R.drawable.mibox_sym_remote, R.drawable.mibox_sym_wifi, R.drawable.mibox_sym_auto_awesome, R.drawable.mibox_tile_box,
            R.drawable.mibox_ic_storage};
    /** A little air before these: what one sees, what one uses, how the box is doing. */
    private static final List<Integer> GAPS = java.util.Arrays.asList(REMOTE, PERF);

    /** What each family is for, while the remote is on its name. */
    private static final String[] ABOUT = {"L’heure, les onglets, les couleurs et les mouvements de l’accueil.", Light.ON ? "Trois fonds fixes, choisis pour que cette box reste rapide." : "Treize fonds animés, leurs couleurs et leur rythme.",
            "La barre de volume, et un plafond pour la nuit.", "Ce que la télé affiche quand personne ne s’en sert.",
            "L’ouverture après un redémarrage, et son son.", "Ce qu’ouvrent les boutons de la télécommande, et les applis installées.",
            "La connexion et l’enceinte utilisées en ce moment.", "Processeur, mémoire et réseau en direct, et l’équilibre entre beauté et fluidité.",
            "Tout ce que la box dit d’elle-même, les mises à jour, et ce à quoi LaunchOS a accès.", "Des réglages tout prêts, et une copie des vôtres."};

    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout families, list;
    private ScrollView listScroll;
    private TextView title, about, note;
    private Preview preview;
    private static final int PREVIEW = 288;
    private final Row[] names = new Row[FAMILIES.length];
    private int family;
    /** While a setting's values are listed: the setting, and what it was. */
    private Option picking;
    private String was;
    private Row pickedFrom;
    private int back;
    private boolean sub;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int side = Vision.px(this, 36), top = Vision.px(this, 27);
        LinearLayout root = new LinearLayout(this);
        root.setBackgroundResource(R.drawable.mibox_page);
        root.setPadding(side, top, Vision.px(this, 48), 0);
        root.setClipChildren(false);
        root.setClipToPadding(false);

        LinearLayout left = column();
        left.setClipChildren(true);
        TextView name = Vision.text(this, "Réglages", Vision.TITLE, Vision.IVORY, true);
        name.setPadding(Vision.px(this, 14), 0, 0, Vision.px(this, 14));
        left.addView(name);
        ScrollView fs = scroller();
        families = column();
        families.setPadding(0, 0, 0, Vision.px(this, 27));
        fs.addView(families);
        left.addView(fs);
        root.addView(left, new LinearLayout.LayoutParams(Vision.px(this, 216), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout mid = column();
        mid.setClipChildren(true);
        mid.setPadding(Vision.px(this, 20), 0, Vision.px(this, 28), 0);
        title = Vision.text(this, "", Vision.TITLE, Vision.IVORY, true);
        title.setPadding(Vision.px(this, 18), 0, 0, Vision.px(this, 14));   // on the same line as "Réglages"
        mid.addView(title);
        listScroll = scroller();
        list = new Panels(this);
        listScroll.addView(list);
        mid.addView(listScroll);
        root.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout right = column();
        right.setPadding(0, Vision.px(this, 48), 0, 0);   // the first panel's top
        preview = new Preview(this);
        right.addView(preview, new LinearLayout.LayoutParams(Vision.px(this, PREVIEW), Vision.px(this, PREVIEW * 9 / 16f)));
        about = Vision.wrap(Vision.text(this, "", Vision.HEADING, Vision.IVORY, true), 2);
        about.setPadding(0, Vision.px(this, 20), 0, 0);
        right.addView(about);
        note = Vision.wrap(Vision.text(this, "", Vision.SMALL, Vision.IVORY_2, false), 6);
        note.setLineSpacing(0, 1.25f);
        note.setPadding(0, Vision.px(this, 8), 0, 0);
        right.addView(note);
        root.addView(right, new LinearLayout.LayoutParams(Vision.px(this, PREVIEW), ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        Row search = new Row(this, R.drawable.mibox_ic_search, "Rechercher", null, "");
        search.click(() -> open(new Intent(this, VisionSearchActivity.class)));
        search.setMinimumHeight(Vision.px(this, 40));
        families.addView(search);
        for (int i = 0; i < FAMILIES.length; i++) {
            int f = i;
            Row r = names[i] = new Row(this, ICONS[i], FAMILIES[i], null, "");
            r.setMinimumHeight(Vision.px(this, 40));
            r.setOnFocusChangeListener((v, on) -> {
                if (on && !emptying) pass(f);
                if (on) tell(FAMILIES[f], ABOUT[f]);
            });
            r.click(() -> {
                settle();
                focusList(0);
            });
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (GAPS.contains(i)) rp.topMargin = Vision.px(this, 10);
            families.addView(r, rp);
        }
        family = -1;
        int from = Math.max(0, Math.min(FAMILIES.length - 1, getIntent().getIntExtra(FAMILY, 0)));
        show(from);
        names[from].requestFocus();
        String found = getIntent().getStringExtra(OPTION);
        if (getIntent().hasExtra(FAMILY)) {
            list.post(() -> {
                int at = 0;
                for (int i = 0; i < list.getChildCount(); i++) {
                    Object o = list.getChildAt(i).getTag();
                    if (o instanceof Option && ((Option) o).key.equals(found)) at = i;
                }
                focusList(at);
            });
        }
    }

    private void heading(String s) {
        title.setText(Vision.french(s));
    }

    /** On the right, under the picture: what the remote is on. */
    private void tell(String what, String why) {
        about.setText(Vision.french(what));
        note.setText(Vision.french(why == null ? "" : why));
    }

    private void heading(String of, boolean first) {
        TextView t = Vision.text(this, of, Vision.LABEL, Vision.IVORY_3, true);
        t.setPadding(Vision.px(this, 14), Vision.px(this, first ? 0 : 22), 0, Vision.px(this, 10));
        list.addView(t);
    }

    /** The lines come in from the side they belong to: 1 going deeper, -1 coming back, 0 for another family. */
    private void arrive(int from) {
        if (!Vision.moves(this)) return;
        float d = Vision.dp(this);
        list.setAlpha(0f);
        list.setTranslationX(28 * d * from);
        list.setTranslationY(from == 0 ? 14 * d : 0);
        list.animate().alpha(1f).translationX(0f).translationY(0f).setDuration(260).setInterpolator(com.gathin.launchos.design.Motion.ENTER).withLayer().start();
    }

    /** The settings' column: every run of lines stands on one rounded panel. */
    private static final class Panels extends LinearLayout {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        Panels(Activity a) {
            super(a);
            setOrientation(VERTICAL);
            int in = Vision.px(a, 4);
            setPadding(in, in, in, Vision.px(a, 27));
            setWillNotDraw(false);
            paint.setColor(0xFF14171D);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float in = 4 * Vision.dp(getContext()), r = 18 * Vision.dp(getContext());
            for (int i = 0; i < getChildCount(); i++) {
                if (!(getChildAt(i) instanceof Row)) continue;
                int from = i;
                while (i + 1 < getChildCount() && getChildAt(i + 1) instanceof Row) i++;
                View a = getChildAt(from), z = getChildAt(i);
                c.drawRoundRect(a.getLeft() - in, a.getTop() - in, a.getRight() + in, z.getBottom() + in, r, r, paint);
            }
        }
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setClipChildren(false);
        return l;
    }

    private ScrollView scroller() {
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.setClipToPadding(false);
        s.setFadingEdgeLength(Vision.px(this, 36));
        s.setVerticalFadingEdgeEnabled(true);
        return s;
    }

    @Override
    protected void onResume() {
        super.onResume();
        preview.resume();
        if (picking == null && !sub) refill();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (picking != null) cancelPick();
        preview.pause();
        main.removeCallbacks(ahead);
    }

    private void refill() {
        forget();   // anything may have changed meanwhile
        int at = list.indexOfChild(list.getFocusedChild());
        fill();
        if (at >= 0) focusList(at);
    }

    /**
     * The remote goes over a family's name: its settings come once it rests there, so that running down the list builds
     * nothing that nobody sees.
     */
    private void pass(int f) {
        main.removeCallbacks(settle);
        main.removeCallbacks(ahead);
        passing = f;
        if (f != family) main.postDelayed(settle, 110);
        else main.postDelayed(ahead, 500);
    }

    private int passing = -1;
    private final Runnable settle = this::settle;

    private void settle() {
        main.removeCallbacks(settle);
        if (passing >= 0 && passing != family) show(passing);
    }

    private void show(int f) {
        if (sub || picking != null || family == SAVED) forget();   // its lines are not on show, or it may have changed the others
        family = f;
        passing = f;
        for (int i = 0; i < FAMILIES.length; i++) names[i].setSelected(i == f);
        list = kept[f] != null ? kept[f] : new Panels(this);
        if (kept[f] == null) fill();
        else heading(FAMILIES[f]);
        kept[f] = CHANGING.contains(f) ? null : list;
        emptying = true;
        listScroll.removeAllViews();
        emptying = false;
        listScroll.addView(list);
        main.removeCallbacks(ahead);
        main.postDelayed(ahead, 500);
        arrive(0);
        listScroll.scrollTo(0, 0);
        // On its own, a little later: the list and the picture built at once would hold the remote back.
        preview.next(f);
    }

    // A family's lines take a few pictures' time to build: they are kept, and the ones not seen yet are built one by one
    // while the remote rests. Not those that tell how the box is doing right now.
    private static final java.util.List<Integer> CHANGING = java.util.Arrays.asList(NETWORK, SYSTEM, SAVED);
    private final LinearLayout[] kept = new LinearLayout[FAMILIES.length];
    private final Runnable ahead = this::ahead;

    /** A choice was made here: the other families may show it too. */
    private void others() {
        LinearLayout mine = kept[family];
        forget();
        kept[family] = mine;
    }

    private void forget() {
        java.util.Arrays.fill(kept, null);
    }

    private void ahead() {
        if (sub || picking != null || isFinishing()) return;
        for (int f = 0; f < kept.length; f++) {
            if (kept[f] != null || f == family || CHANGING.contains(f)) continue;
            int now = family;
            LinearLayout shown = list;
            family = f;
            list = kept[f] = new Panels(this);
            fill();
            family = now;
            list = shown;
            heading(FAMILIES[now]);
            main.postDelayed(ahead, 120);
            return;
        }
    }

    /** Set while the list loses its lines: the focus then lands anywhere for a moment, and that is not a choice. */
    private boolean emptying;

    private void empty() {
        emptying = true;
        list.removeAllViews();
        emptying = false;
    }

    private void focusList(int from) {
        for (int i = Math.min(from, list.getChildCount() - 1); i >= 0 && i < list.getChildCount(); i++) {
            if (list.getChildAt(i).isFocusable()) {
                list.getChildAt(i).requestFocus();
                return;
            }
        }
    }

    // ---- a family's lines ----

    private void fill() {
        sub = false;
        empty();
        heading(FAMILIES[family]);
        switch (family) {
            case HOME:
                heading("L’heure", true);
                options(Vision.CLOCK, Vision.FACE);
                heading("Ce que montre l’accueil", false);
                options(Vision.TAB, Vision.RESUME, Vision.CAP_NET, Vision.CAP_AUDIO);
                heading("Couleurs et mouvements", false);
                options(Vision.ACCENT, Vision.TEXT);
                options(Vision.MOTIONS);
                heading("L’ancien accueil", false);
                options(Vision.HOME);
                action("Réglages de l’accueil classique", "Colonnes, dock, ordre des applis", "", this::classic);
                break;
            case SCENES:
                if (Light.ON) {
                    options(Vision.SCENES);
                    break;
                }
                action("Galerie", "Tous les fonds, en grand", Vision.SCENE.nameOf(Vision.stored(this, Vision.SCENE)),
                        () -> open(new Intent(this, ScenesActivity.class)));
                heading("Le fond choisi", false);
                options(Vision.PALETTE, Vision.EFFECT, Vision.SPEED, Vision.LIGHT);
                heading("Tout seul", false);
                options(Vision.TURN);
                break;
            case SOUND:
                if (!RemoteKeysService.on()) {
                    action("Activer la barre", "Elle s’affiche grâce au service « Boutons de la télécommande ».", "Service coupé",
                            () -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                }
                heading("Barre de volume", RemoteKeysService.on());
                options(Vision.SOUND);
                heading("La nuit", false);
                options(Vision.NIGHTS);
                break;
            case SLEEP:
                heading("À l’écran", true);
                options(Vision.SLEEP);
                heading("Quand", false);
                dream();
                break;
            case START:
                options(Vision.START);
                action("Revoir l’ouverture", "En grand, avec son son.", "", () -> BootSplash.replay(this));
                break;
            case REMOTE:
                heading("La télécommande", true);
                action("Boutons des applis", "L’appli ouverte par les boutons Netflix, YouTube et Prime Video", "", () -> open(new Intent(this, RemoteKeysActivity.class)));
                action("Service LaunchOS", "Barre de volume, boutons et mise en veille", RemoteKeysService.on() ? "Actif" : "Coupé",
                        () -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                heading("Les applis", false);
                action("Musique", "Le lecteur de LaunchOS", "", () -> open(new Intent(this, MusicActivity.class)));
                action("Lecture des autres applis", "Demande l’accès aux notifications : LaunchOS les compte, sans les lire.",
                        NowPlaying.allowed(this) ? "Autorisé" : "Non autorisé", () -> open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
                action("Applis installées", "Écran d’Android. Pour en supprimer une : maintenir OK dessus, à l’accueil.", "",
                        () -> open(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)));
                break;
            case NETWORK:
                network();
                break;
            case PERF:
                action("Moniteur en direct", "Processeur, mémoire, réseau et fluidité, chaque seconde", "", () -> monitor(0));
                options(Vision.PERF);
                break;
            case SYSTEM:
                action("Infos du système", "Appareil, Android, écran, son, vidéo, réseau, mémoire et applis", "", () -> monitor(1));
                Row updates = action("Mises à jour de LaunchOS", null, BuildConfig.MIBOX_VERSION, () -> open(new Intent(this, UpdatesActivity.class)));
                if (CareActivity.offered(this)) updates.hold(() -> open(new Intent(this, CareActivity.class)));
                heading("En bref", false);
                for (Map.Entry<String, String> x : Health.read(this).entrySet()) info(x.getKey(), null, x.getValue());
                heading("Accès et sécurité", false);
                boolean adb = Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) != 0;
                info("Débogage Android", "À couper quand les réglages de la box sont finis.", adb ? "Actif" : "Coupé");
                info("Service d’accessibilité", "LaunchOS ne lit jamais l’écran.", RemoteKeysService.on() ? "Actif" : "Coupé");
                info("Notifications", "Seulement leur nombre et la lecture en cours.", NowPlaying.allowed(this) ? "Autorisé" : "Non autorisé");
                action("Sécurité d’Android", null, "", () -> open(new Intent(Settings.ACTION_SECURITY_SETTINGS)));
                break;
            default:
                backup();
        }
    }

    private void options(Option... all) {
        for (Option o : all) {
            Row r = new Row(this, 0, o.label, null, o.nameOf(Vision.stored(this, o)));
            if (o == Vision.BAR_PLACE) placeOf(r);
            if (o.isToggle()) r.toggle(Option.ON.equals(Vision.stored(this, o)));
            r.setTag(o);
            r.setOnFocusChangeListener((v, on) -> {
                if (on) tell(o.label, (o.hint == null ? "" : o.hint + "\n") + "D’origine : " + o.nameOf(o.def).toLowerCase(java.util.Locale.FRANCE)
                        + ". Maintenir OK y revient.");
            });
            r.click(() -> {
                if (o == Vision.SCENE && !Light.ON) open(new Intent(this, ScenesActivity.class));
                else if (o.isToggle()) set(r, o, Option.ON.equals(Vision.stored(this, o)) ? Option.OFF : Option.ON);
                else pick(r, o);
            });
            r.hold(() -> {
                set(r, o, o.def);
                Toast.makeText(this, Vision.french(o.label + " : valeur d’origine"), Toast.LENGTH_SHORT).show();
            });
            list.addView(r);
        }
    }

    private void set(Row r, Option o, String value) {
        Vision.set(this, o, value);
        others();
        if (o == Vision.PROFILE) SafetyNet.forgive(this);
        if (o.isToggle()) r.toggle(Option.ON.equals(value));
        else r.value(o.nameOf(value));
        for (int i = 0; o == Vision.BAR_COVER && i < list.getChildCount(); i++)
            if (list.getChildAt(i).getTag() == Vision.BAR_PLACE) placeOf((Row) list.getChildAt(i));
        preview.changed();
    }

    /** The bar that covers Android's own can only stand where that one is: its place is no choice then. */
    private void placeOf(Row r) {
        boolean fixed = Vision.on(this, Vision.BAR_COVER);
        r.value(fixed ? "Sur celle d’Android" : Vision.BAR_PLACE.nameOf(Vision.stored(this, Vision.BAR_PLACE)));
        r.setEnabled(!fixed);
        r.setFocusable(!fixed);
        r.setAlpha(fixed ? 0.5f : 1f);
    }

    private Row action(String name, String hint, String value, Runnable r) {
        Row x = new Row(this, 0, name, null, value).click(r);
        x.setOnFocusChangeListener((v, on) -> {
            if (on) tell(name, hint);
        });
        list.addView(x);
        return x;
    }

    private void info(String name, String hint, String value) {
        Row r = new Row(this, 0, name, null, value);
        r.setClickable(false);
        r.setMinimumHeight(Vision.px(this, 40));
        r.setOnFocusChangeListener((v, on) -> {
            if (on) tell(name, hint == null ? ABOUT[family] : hint);
        });
        list.addView(r);
    }

    // ---- choosing a value ----

    private void pick(Row from, Option o) {
        back = list.indexOfChild(from);
        picking = o;
        was = Vision.stored(this, o);
        pickedFrom = from;
        empty();
        heading(o.label);
        int at = Math.max(0, o.indexOf(was));
        for (int i = 0; i < o.values.length; i++) {
            String v = o.values[i];
            String mark = v.equals(was) ? "Actuel" : v.equals(o.def) ? "D’origine" : "";
            Row r = new Row(this, 0, o.names[i], null, mark);
            r.setMinimumHeight(Vision.px(this, 40));
            r.setOnFocusChangeListener((x, on) -> {
                if (!on || picking != o) return;
                tell(o.names[o.indexOf(v)], "OK pour garder ce choix, Retour pour ne rien changer.");
                Vision.set(this, o, v);
                preview.changed();
            });
            r.click(() -> {
                Vision.set(this, o, v);
                if (o == Vision.PROFILE) SafetyNet.forgive(this);
                endPick();
            });
            list.addView(r);
        }
        list.getChildAt(at).requestFocus();
        arrive(1);
    }

    private void cancelPick() {
        Vision.set(this, picking, was);
        endPick();
    }

    private void endPick() {
        picking = null;
        pickedFrom = null;
        others();
        fill();
        focusList(back);
        arrive(-1);
        preview.changed();
    }

    // ---- the families with more than settings ----

    private void network() {
        NetworkStatus n = NetworkStatus.read(this);
        AudioOut a = AudioOut.read(this);
        info("Connexion", null, !n.online ? "Hors ligne" : n.ethernet ? "Câble" : "Wi-Fi");
        info("Internet", null, n.internet ? "Disponible" : "Absent");
        info("DNS privé", null, n.privateDns ? n.privateDnsHost == null ? "Automatique" : n.privateDnsHost : "Coupé");
        info("Sortie audio", null, a.name);
        action("Enceintes et accessoires", "Écran Bluetooth d’Android", "", () -> open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        action("Réseau", "Écran d’Android", "", () -> open(new Intent(Settings.ACTION_WIFI_SETTINGS)));
    }

    private void dream() {
        action("Aperçu en grand", "N’importe quelle touche le ferme", "", () -> open(new Intent(this, DreamPreviewActivity.class)));
        boolean can = DreamSettings.canWrite(this);
        if (!can) {
            info("Réglages d’Android", "LaunchOS n’a pas le droit de les changer sur cette box.", "");
            return;
        }
        Row on = action("Veille de LaunchOS", "Remplace l’économiseur d’écran d’Android", DreamSettings.active(this) ? "Activé" : "Désactivé", () -> {
        });
        on.click(() -> {
            DreamSettings.setActive(this, !DreamSettings.active(this));
            on.value(DreamSettings.active(this) ? "Activé" : "Désactivé");
        });
        Row start = action("Démarrer après", null, minutes(), () -> {
        });
        start.click(() -> {
            DreamSettings.setStartMinutes(this, next(DreamSettings.START_MIN, DreamSettings.startMinutes(this)));
            start.value(minutes());
        });
        Row off = action("Éteindre la télé après", null, hours(), () -> {
        });
        off.click(() -> {
            DreamSettings.setOffHours(this, next(DreamSettings.OFF_HOURS, DreamSettings.offHours(this)));
            off.value(hours());
        });
    }

    static int next(int[] all, int now) {
        for (int i = 0; i < all.length; i++) if (all[i] == now) return all[(i + 1) % all.length];
        return all[0];
    }

    private String minutes() {
        int m = DreamSettings.startMinutes(this);
        return m < 0 ? "Autre" : m + " min";
    }

    private String hours() {
        int h = DreamSettings.offHours(this);
        return h == 0 ? "Jamais" : h > 0 ? h + " h" : DreamSettings.offMinutes(this) > 0 ? DreamSettings.offMinutes(this) + " min" : "Autre";
    }

    private void monitor(int page) {
        open(new Intent(this, MonitorActivity.class).putExtra(MonitorActivity.PAGE, page));
    }

    private void backup() {
        if (!Light.ON) {   // they are about what the light edition leaves out
            heading("Des réglages tout prêts", true);
            action("Quotidien", "Équilibré, fond Prisme, barre Épure", "", () -> use("quotidien", "Quotidien"));
            action("Cinéma", "Cinématique, fond Nébuleuse, barre Filet en bas", "", () -> use("cinema", "Cinéma"));
            action("Nuit", "Noir pur, barre Filet, volume plafonné la nuit", "", () -> use("nuit", "Nuit"));
        }
        heading("Une copie des vôtres", Light.ON);
        action("Exporter les réglages", "Un fichier lisible, sans compte ni nom de réseau", "", () -> {
            String at = Backup.export(this);
            Toast.makeText(this, at == null ? "L’export n’a pas pu être écrit." : "Réglages enregistrés dans " + at + ".", Toast.LENGTH_LONG).show();
        });
        action("Importer des réglages", "Les différences s’affichent avant de rien changer", "", this::restore);
        action("Tout remettre à l’origine", "Les favoris et l’accueil classique ne bougent pas", "", () -> confirm("Remettre les réglages Vision à l’origine ?", () -> {
            Backup.reset(this);
            Toast.makeText(this, "Réglages d’origine.", Toast.LENGTH_SHORT).show();
        }));
    }

    private void use(String key, String name) {
        Backup.use(this, key);
        preview.family(family);
        Toast.makeText(this, Vision.french(name + " : c’est en place."), Toast.LENGTH_SHORT).show();
    }

    private void restore() {
        JSONObject f = Backup.find(this);
        if (f == null) {
            Toast.makeText(this, "Aucune sauvegarde de LaunchOS trouvée.", Toast.LENGTH_LONG).show();
            return;
        }
        List<String> d;
        try {
            d = Backup.differences(Backup.current(this), f);
        } catch (JSONException e) {
            return;
        }
        if (d.isEmpty()) {
            Toast.makeText(this, "La sauvegarde est identique aux réglages actuels.", Toast.LENGTH_LONG).show();
            return;
        }
        confirm("Importer ces réglages ?", () -> {
            Backup.apply(this, f);
            Toast.makeText(this, "Réglages importés.", Toast.LENGTH_SHORT).show();
        });
        for (String s : d) list.addView(new Row(this, 0, s, null, "").info());
    }

    private void confirm(String question, Runnable yes) {
        sub = true;
        back = list.indexOfChild(list.getFocusedChild());
        empty();
        heading(question);
        tell(question, "Retour pour ne rien changer.");
        action("Annuler", null, "", this::closeSub);
        action("Continuer", null, "", () -> {
            yes.run();
            closeSub();
            preview.family(family);
        });
        focusList(0);
    }

    private void closeSub() {
        fill();
        focusList(back);
    }

    private void classic() {
        open(new Intent().setClassName(this, MiboxInit.SETTINGS));
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.mibox_screen_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    // ---- the remote ----

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_BACK) {
            if (!down) {
                if (picking != null) cancelPick();
                else if (sub) closeSub();
                else if (list.hasFocus()) names[family].requestFocus();
                else finish();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down && families.hasFocus()) {
                settle();
                focusList(0);
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (down && list.hasFocus() && picking == null && !sub) names[family].requestFocus();
            return true;
        }
        // Up and down stay in their column.
        if (down && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN)) {
            LinearLayout in = list.hasFocus() ? list : families;
            int step = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
            for (int i = in.indexOfChild(in.getFocusedChild()) + step; i >= 0 && i < in.getChildCount(); i += step) {
                if (in.getChildAt(i).isFocusable()) {
                    in.getChildAt(i).requestFocus();
                    break;
                }
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // ---- what the setting does, live ----

    /** A small screen: the home's background with the thing being set in front of it. */
    private static final class Preview extends FrameLayout {
        private final Activity a;
        private final SceneView scene;
        private final FrameLayout front;
        private int family;
        private boolean on;
        private BarView bar;
        private OpeningView opening;
        private long from;
        private float level = 0.35f;

        Preview(Activity a) {
            super(a);
            this.a = a;
            setBackground(Edge.glass(a, 18, Vision.BLACK));
            float r = 18 * Vision.dp(a);
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
                }
            });
            setClipToOutline(true);
            scene = new SceneView(a, 480, 270);
            if (!Light.ON) addView(scene);   // never on screen, it never wakes OpenGL
            front = new FrameLayout(a);
            addView(front);
        }

        void resume() {
            on = true;
            family(family);
        }

        void next(int f) {
            removeCallbacks(again);
            family = f;
            postDelayed(again, 50);
        }

        /** A value changed: a wallpaper's only changes the wallpaper; the rest is drawn again once the remote rests. */
        void changed() {
            removeCallbacks(again);
            if (family == SCENES) look();
            else postDelayed(again, 90);
        }

        private final Runnable again = () -> family(family);

        private void look() {
            if (Light.ON) {
                android.graphics.drawable.Drawable d = family == SLEEP || family == START ? null : Still.of(a, false);
                front.setBackground(d);
                return;
            }
            SceneView.Look l = family == SLEEP || family == START ? null : Vision.look(a, 0);
            scene.setVisibility(l == null ? INVISIBLE : VISIBLE);
            if (l == null) {
                scene.pause();
            } else {
                scene.show(l);
                scene.resume();
            }
        }

        void pause() {
            on = false;
            removeCallbacks(again);
            scene.pause();
            removeCallbacks(beat);
            front.removeAllViews();
        }

        void family(int f) {
            family = f;
            if (!on) return;
            removeCallbacks(beat);
            front.removeAllViews();
            bar = null;
            opening = null;
            look();
            if (f == SOUND) {
                bar = new BarView(a);
                bar.animated(Vision.moves(a));
                BarView.Look look = new BarView.Look(a, Vision.get(a, Vision.BAR_STYLE));
                bar.look(look);
                // The bar as it is, on a screen about half the size.
                FrameLayout screen = new FrameLayout(a);
                screen.addView(bar, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, VolumeBar.gravity(look.place)));
                small(screen, Vision.px(a, 626));
                bar.level(level, false, "JBL", false, true);
                bar.enter();
                postDelayed(beat, 900);
            } else if (f == SLEEP) {
                AmbientView v = new AmbientView(a);
                small(v, a.getResources().getDisplayMetrics().widthPixels);
            } else if (f == START) {
                opening = new OpeningView(a);
                front.addView(opening);
                from = android.os.SystemClock.uptimeMillis() - Math.round(OpeningView.FROM * OpeningView.LENGTH_MS);
                if (Vision.moves(a) && Vision.on(a, Vision.START_ANIM)) post(beat);
                else opening.at(1);
            } else {
                LinearLayout m = new LinearLayout(a);
                m.setOrientation(LinearLayout.VERTICAL);
                m.setPadding(Vision.px(a, 16), Vision.px(a, 12), Vision.px(a, 16), Vision.px(a, 14));
                String look = Vision.get(a, Vision.CLOCK);
                ClockView t = new ClockView(a, "grande".equals(look) ? 40 : 19, Vision.IVORY);
                t.set("21:30");
                t.setVisibility("aucune".equals(look) ? INVISIBLE : VISIBLE);
                m.addView(t);
                m.addView(new View(a), new LinearLayout.LayoutParams(1, 0, 1f));
                TextView tab = Vision.text(a, Vision.TAB.nameOf(Vision.get(a, Vision.TAB)), 12, Vision.IVORY, true);
                tab.setPadding(Vision.px(a, 9), Vision.px(a, 4), Vision.px(a, 9), Vision.px(a, 4));
                tab.setBackground(Edge.glass(a, 12, 0x29FFFFFF));
                m.addView(tab, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
                LinearLayout row = new LinearLayout(a);
                row.setPadding(0, Vision.px(a, 10), 0, 0);
                row.setClipChildren(false);
                row.setClipToPadding(false);   // the focused card is drawn a little larger than its place
                m.setClipChildren(false);
                m.setClipToPadding(false);
                front.setClipChildren(false);
                for (int i = 0; i < 4; i++) {
                    View c = new View(a);
                    c.setBackground(Edge.glass(a, 7, 0xE61E222A));
                    if (i == 0) {
                        c.setForeground(new Edge(a, 7, 3));
                        float s = 1 + Vision.number(a, Vision.FOCUS) / 100f;
                        c.setScaleX(s);
                        c.setScaleY(s);
                    }
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Vision.px(a, 56), Vision.px(a, 32));
                    p.setMarginEnd(Vision.px(a, 10));
                    row.addView(c, p);
                }
                m.addView(row);
                front.addView(m);
            }
        }

        /** A screen {@code w} pixels wide, shown at the preview's size. */
        private void small(View v, int w) {
            int h = w * 9 / 16;
            front.addView(v, new LayoutParams(w, h));
            v.setPivotX(0);
            v.setPivotY(0);
            float s = (float) Vision.px(a, PREVIEW) / w;
            v.setScaleX(s);
            v.setScaleY(s);
        }

        private final Runnable beat = this::beat;

        private void beat() {
            if (!on) return;
            if (bar != null) {
                level = level > 0.7f ? 0.25f : level + 0.17f;
                bar.level(level, false, "JBL", false, false);
                postDelayed(beat, 1100);
            } else if (opening != null) {
                float t = (float) (android.os.SystemClock.uptimeMillis() - from) / OpeningView.LENGTH_MS;
                opening.at(Math.min(1, t));
                if (t < 1) postOnAnimation(beat);
            }
        }
    }
}
