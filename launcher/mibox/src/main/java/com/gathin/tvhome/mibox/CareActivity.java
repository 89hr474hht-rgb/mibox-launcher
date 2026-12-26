package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The first Mi Box S's cleaning, once: switches off again what came back (Care), builds LaunchOS whole for its
 * processor, then disappears from the settings for good. An app may not disable another one by itself, so it goes through
 * the box's own debugging port, which the owner has to have opened and to allow on the screen (LocalAdb). Reached by
 * holding OK on "Mises à jour de LaunchOS", on that box only.
 */
public final class CareActivity extends Activity {
    private static final String PREFS = "mibox_care";
    private static final String DONE = "done";
    private static final int ASK_MS = 90_000, COMMAND_MS = 30_000, BUILD_MS = 6 * 60_000;

    private LinearLayout list;
    private TextView told;
    private final boolean[] wanted = new boolean[Care.GROUPS.length];
    private boolean working, finished;
    /** Kept open until the owner has chosen to shut the way in or not: Android then asks its question once. */
    private LocalAdb session;
    /** Set while Android's question waits for its answer. */
    private volatile LocalAdb asking;

    /** Whether the settings still lead here. */
    static boolean offered(Context c) {
        return Light.ON && !prefs(c).getBoolean(DONE, false);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.mibox_page);
        int side = Vision.px(this, 48);
        root.setPadding(side, Vision.px(this, 27), side, 0);
        TextView title = Vision.text(this, "Nettoyage de la box", Vision.TITLE, Vision.IVORY, true);
        root.addView(title);
        told = Vision.wrap(Vision.text(this, "", Vision.BODY, Vision.IVORY_2, false), 3);
        told.setPadding(0, Vision.px(this, 10), 0, Vision.px(this, 16));
        told.setMinLines(2);
        root.addView(told, new LinearLayout.LayoutParams(Vision.px(this, 700), ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, Vision.px(this, 27));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(Vision.px(this, 700), 0, 1f));
        setContentView(root);
        for (int i = 0; i < wanted.length; i++) wanted[i] = !Care.GROUPS[i].asked;
        if (!offered(this)) finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!working && !finished) look();
        // Android's question has gone: a yes is known at once, a no is never told.
        if (asking != null) told.postDelayed(() -> {
            LocalAdb a = asking;
            if (a != null) a.close();
        }, 4000);
    }

    // ---- before ----

    /** What is switched on now, and whether the way in is open. */
    private void look() {
        new Thread(() -> {
            List<List<String>> all = new ArrayList<>();
            for (Care.Group g : Care.GROUPS) all.add(on(g));
            boolean open = LocalAdb.open();
            runOnUiThread(() -> {
                if (!isDestroyed() && !working && !finished) plan(all, open);
            });
        }, "care").start();
    }

    private List<String> on(Care.Group g) {
        List<String> out = new ArrayList<>();
        for (String p : g.packages) if (enabled(p)) out.add(p);
        return out;
    }

    private boolean enabled(String pkg) {
        try {
            return getPackageManager().getApplicationInfo(pkg, 0).enabled;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean isHome() {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && getPackageName().equals(r.activityInfo.packageName);
    }

    private void plan(List<List<String>> all, boolean open) {
        int at = Math.max(0, list.indexOfChild(list.getFocusedChild()));
        list.removeAllViews();
        told.setText(Vision.french(open ? "Coupe ce qui s’est réactivé, puis prépare LaunchOS pour le processeur de cette box. Rien n’est désinstallé."
                : "Il faut d’abord ouvrir le débogage : Réglages d’Android, Préférences relatives à l’appareil, À propos, 7 fois OK sur Build ; puis Options pour les développeurs, Débogage USB."));
        Row go = new Row(this, 0, open ? "Lancer le nettoyage" : "Ouvrir les réglages d’Android", null, open ? "2 à 5 minutes" : "");
        go.click(open ? this::start : this::developer);
        list.addView(go);
        for (int i = 0; i < Care.GROUPS.length; i++) {
            int g = i;
            int n = all.get(i).size();
            Row r = new Row(this, 0, Care.GROUPS[i].name + (n == 0 ? " : rien à couper" : n == 1 ? " : 1 à couper" : " : " + n + " à couper"), Care.GROUPS[i].hint, "");
            if (n == 0) {
                r.info();
                r.setAlpha(0.6f);
            } else {
                r.toggle(wanted[i]).click(() -> r.toggle(wanted[g] = !wanted[g]));
            }
            list.addView(r);
        }
        View f = list.getChildAt(Math.min(at, list.getChildCount() - 1));
        (f.isFocusable() ? f : go).requestFocus();
    }

    private void developer() {
        for (String a : new String[]{Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_SETTINGS}) {
            try {
                startActivity(new Intent(a));
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Closed until the seven presses on some builds: Android's settings then.
            }
        }
    }

    // ---- the work ----

    private void start() {
        working = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        list.removeAllViews();
        say("Connexion à la box…");
        List<String> todo = new ArrayList<>();
        for (int i = 0; i < wanted.length; i++) if (wanted[i]) todo.addAll(on(Care.GROUPS[i]));
        if (!isHome()) todo.remove(Care.STOCK_HOME);
        new Thread(() -> {
            List<String> left = new ArrayList<>(todo);
            String problem = null;
            boolean fast = false;
            try {
                LocalAdb adb = session = LocalAdb.connect(a -> {
                    asking = a;
                    say("Android affiche une question : descendez sur OK ou Autoriser, et validez. Inutile de cocher « Toujours ».");
                }, ASK_MS);
                asking = null;
                for (int i = 0; i < todo.size(); i++) {
                    String p = todo.get(i);
                    say("Nettoyage " + (i + 1) + " sur " + todo.size() + "…");
                    if (Care.disabled(adb.run(Care.disable(p), COMMAND_MS))) left.remove(p);
                }
                say("Préparation de LaunchOS pour ce processeur. Une à trois minutes, sans rien toucher…");
                fast = adb.run(Care.build(getPackageName()), BUILD_MS).endsWith("Success");
                if (enabled("com.gathin.launchos.tv")) adb.run(Care.build("com.gathin.launchos.tv"), BUILD_MS);
            } catch (IOException | RuntimeException e) {
                Logs.failed("CareActivity.start", e);
                problem = asking != null ? "Android n’a pas reçu d’accord. Recommencez, et choisissez OK ou Autoriser dans sa fenêtre."
                        : "La box a refusé la connexion. Vérifiez que le débogage USB est activé, puis relancez.";
            }
            asking = null;
            for (String p : todo) if (!left.contains(p) && enabled(p)) left.add(p);   // Android's word is checked
            String wrong = problem;
            boolean quick = fast;
            runOnUiThread(() -> over(todo.size(), left, quick, wrong));
        }, "care").start();
    }

    private void say(String s) {
        runOnUiThread(() -> told.setText(Vision.french(s)));
    }

    private void over(int all, List<String> left, boolean fast, String problem) {
        working = false;
        if (problem != null || !left.isEmpty() || isDestroyed()) hangUp();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (isDestroyed()) return;
        list.removeAllViews();
        if (problem != null || !left.isEmpty()) {
            told.setText(Vision.french(problem != null ? problem : (all - left.size()) + " sur " + all + " coupés. Ceux-ci ont résisté :"));
            list.addView(new Row(this, 0, "Recommencer", null, "").click(this::look));
            if (problem == null) for (String p : left) list.addView(new Row(this, 0, p, null, "").info());
            list.getChildAt(0).requestFocus();
            return;
        }
        finished = true;
        prefs(this).edit().putBoolean(DONE, true).commit();
        told.setText(Vision.french((all == 0 ? "Rien ne s’était réactivé." : all + " élément" + (all > 1 ? "s" : "") + " coupé" + (all > 1 ? "s" : "") + ".")
                + (fast ? " LaunchOS est prêt pour ce processeur." : " LaunchOS n’a pas pu être préparé d’avance, sans gravité.")
                + " Cette page ne reviendra plus."));
        list.addView(new Row(this, 0, "Couper le débogage et terminer", "Conseillé : plus personne sur le réseau ne peut alors commander la box.", "").click(this::shut));
        list.addView(new Row(this, 0, "Terminer", "Le débogage reste ouvert, pour un ordinateur.", "").click(this::finish));
        list.getChildAt(0).requestFocus();
    }

    /** Closes the way in behind us. */
    private void shut() {
        list.removeAllViews();
        say("Fermeture…");
        new Thread(() -> {
            try {
                session.run("settings put global adb_enabled 0", 5000);
            } catch (IOException | RuntimeException ignored) {
                // The port closes under the answer: what counts is read just after.
            }
            android.os.SystemClock.sleep(1500);
            boolean open = LocalAdb.open();
            runOnUiThread(() -> {
                android.widget.Toast.makeText(this, open ? "Le débogage est resté ouvert : à couper dans les options pour les développeurs." : "Débogage coupé.",
                        android.widget.Toast.LENGTH_LONG).show();
                finish();
            });
        }, "care").start();
    }

    private void hangUp() {
        if (session != null) session.close();
        session = null;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (!working) hangUp();
    }

    /** Leaving in the middle would leave half of it done. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        return working && e.getKeyCode() == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(e);
    }
}
