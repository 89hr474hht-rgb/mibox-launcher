package com.gathin.tvhome.mibox;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * LaunchOS's settings as one readable file: export, import after showing what would change, ready-made sets, back to
 * the original values, and the copy kept before the first Vision start. Only settings and app names go in: no account,
 * no address, no network name, no play history.
 */
final class Backup {
    static final String FILE = "launchos-sauvegarde.json", BEFORE = "avant-vision.json";
    private static final int FORMAT = 1;
    private static final String MIGRATED = "migrated";
    /** The classic home's own choices that travel; its caches and counters do not. */
    private static final String CLASSIC = "launcher_settings";
    private static final String[] CLASSIC_KEYS = {"columns", "rows_below_dock", "dock_opacity", "clock_format", "animations", "advanced_effects",
            "wallpaper_choice", "open_on_start"};

    private Backup() {
    }

    // ---- first start ----

    /** Once: keeps a copy of the older settings, then carries over the ones Vision has a place for. */
    static void migrate(Context c) {
        SharedPreferences v = Vision.prefs(c);
        if (v.contains(MIGRATED)) return;
        SharedPreferences.Editor e = v.edit();
        try {
            JSONObject before = new JSONObject();
            before.put(CLASSIC, all(c.getSharedPreferences(CLASSIC, Context.MODE_PRIVATE)));
            before.put("mibox_dream", all(c.getSharedPreferences("mibox_dream", Context.MODE_PRIVATE)));
            Files.write(new File(c.getFilesDir(), BEFORE).toPath(), before.toString(1).getBytes(StandardCharsets.UTF_8));
            Object animations = c.getSharedPreferences(CLASSIC, Context.MODE_PRIVATE).getAll().get("animations");
            for (Map.Entry<String, String> x : carried(animations, DreamSettings.style(c).name()).entrySet()) e.putString(x.getKey(), x.getValue());
        } catch (IOException | JSONException | RuntimeException x) {
            Logs.failed("Backup.migrate", x);   // the original values stand
        }
        e.putBoolean(MIGRATED, true).apply();
    }

    /** What the older settings become. */
    static Map<String, String> carried(Object animations, String dream) {
        Map<String, String> out = new LinkedHashMap<>();
        if (Boolean.FALSE.equals(animations) || "off".equals(animations) || "none".equals(animations)) out.put(Vision.MOTION.key, "aucune");
        if ("BLACK".equals(dream)) out.put(Vision.AMBIENT.key, "noir");
        return out;
    }

    private static JSONObject all(SharedPreferences p) throws JSONException {
        JSONObject o = new JSONObject();
        for (Map.Entry<String, ?> x : p.getAll().entrySet()) o.put(x.getKey(), x.getValue());
        return o;
    }

    // ---- export ----

    static JSONObject current(Context c) throws JSONException {
        JSONObject vision = new JSONObject(), classic = new JSONObject();
        for (Option o : Vision.all()) vision.put(o.key, Vision.stored(c, o));
        vision.put(VisionHome.FAVORITES, Vision.prefs(c).getString(VisionHome.FAVORITES, ""));
        Map<String, ?> old = c.getSharedPreferences(CLASSIC, Context.MODE_PRIVATE).getAll();
        for (String k : CLASSIC_KEYS) if (old.get(k) != null) classic.put(k, old.get(k));
        return new JSONObject().put("format", FORMAT).put("launchos", BuildConfig.MIBOX_VERSION).put("vision", vision).put("classique", classic);
    }

    /** Writes the file where the owner can take it: Downloads, and every storage plugged in. Says where, or null. */
    static String export(Context c) {
        List<String> done = new ArrayList<>();
        try {
            byte[] text = current(c).toString(1).getBytes(StandardCharsets.UTF_8);
            for (File dir : c.getExternalFilesDirs(null)) {
                if (dir == null) continue;
                Files.write(new File(dir, FILE).toPath(), text);
                if (android.os.Environment.isExternalStorageRemovable(dir)) done.add("clé USB");
            }
            if (Build.VERSION.SDK_INT >= 29 && downloads(c, text)) done.add(0, "Téléchargements");
            return done.isEmpty() ? "le dossier de LaunchOS" : String.join(" et ", done);
        } catch (IOException | JSONException | RuntimeException e) {
            Logs.failed("Backup.export", e);
            return null;
        }
    }

    @android.annotation.TargetApi(29)
    private static boolean downloads(Context c, byte[] text) throws IOException {
        ContentResolver r = c.getContentResolver();
        Uri at = mine(c);
        if (at == null) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, FILE);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
            at = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        }
        if (at == null) return false;
        try (OutputStream o = r.openOutputStream(at, "wt")) {
            if (o == null) return false;
            o.write(text);
        }
        return true;
    }

    @android.annotation.TargetApi(29)
    private static Uri mine(Context c) {
        try (Cursor k = c.getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[]{FILE}, null)) {
            return k != null && k.moveToFirst() ? ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, k.getLong(0)) : null;
        }
    }

    // ---- import ----

    /** The newest file found on a storage plugged in, in LaunchOS's folder or in Downloads; null when there is none. */
    static JSONObject find(Context c) {
        File best = null;
        for (File dir : c.getExternalFilesDirs(null)) {
            File f = dir == null ? null : new File(dir, FILE);
            if (f != null && f.isFile() && (best == null || f.lastModified() > best.lastModified())) best = f;
        }
        try {
            if (best != null) return parse(new String(Files.readAllBytes(best.toPath()), StandardCharsets.UTF_8));
            Uri at = Build.VERSION.SDK_INT >= 29 ? mine(c) : null;
            if (at == null) return null;
            try (InputStream in = c.getContentResolver().openInputStream(at)) {
                if (in == null) return null;
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[4096];
                for (int n; (n = in.read(b)) > 0 && out.size() < 1 << 20; ) out.write(b, 0, n);
                return parse(new String(out.toByteArray(), StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            Logs.failed("Backup.find", e);
            return null;
        }
    }

    /** The file's content when it is one of ours and not from a later format; null otherwise. */
    static JSONObject parse(String text) {
        try {
            JSONObject o = new JSONObject(text);
            return o.optInt("format", 0) >= 1 && o.optInt("format") <= FORMAT && o.optJSONObject("vision") != null ? o : null;
        } catch (JSONException e) {
            return null;
        }
    }

    /** One line per setting the file would change: "Style : Lentille, puis Horizon". */
    static List<String> differences(JSONObject now, JSONObject file) {
        List<String> out = new ArrayList<>();
        JSONObject a = now.optJSONObject("vision"), b = file.optJSONObject("vision");
        if (a == null || b == null) return out;
        for (Option o : Vision.all()) {
            String from = o.valid(a.optString(o.key, null)), to = o.valid(b.optString(o.key, null));
            if (b.has(o.key) && !from.equals(to)) out.add(o.label + " : " + o.nameOf(from) + ", puis " + o.nameOf(to));
        }
        if (b.has(VisionHome.FAVORITES) && !b.optString(VisionHome.FAVORITES).equals(a.optString(VisionHome.FAVORITES))) out.add("Favoris : une autre liste");
        JSONObject ca = now.optJSONObject("classique"), cb = file.optJSONObject("classique");
        int old = 0;
        for (String k : CLASSIC_KEYS) if (cb != null && cb.has(k) && !String.valueOf(cb.opt(k)).equals(String.valueOf(ca == null ? null : ca.opt(k)))) old++;
        if (old > 0) out.add("Accueil classique : " + old + (old > 1 ? " réglages" : " réglage"));
        return out;
    }

    /** Applies a file: known settings with known values only, whatever else it holds. */
    static void apply(Context c, JSONObject file) {
        SharedPreferences.Editor e = Vision.prefs(c).edit();
        JSONObject v = file.optJSONObject("vision");
        if (v == null) return;
        for (Option o : Vision.all()) if (v.has(o.key)) e.putString(o.key, o.valid(v.optString(o.key)));
        if (v.has(VisionHome.FAVORITES)) e.putString(VisionHome.FAVORITES, HomeApps.join(HomeApps.split(v.optString(VisionHome.FAVORITES))));
        e.apply();
        JSONObject k = file.optJSONObject("classique");
        if (k == null) return;
        SharedPreferences old = c.getSharedPreferences(CLASSIC, Context.MODE_PRIVATE);
        SharedPreferences.Editor o = old.edit();
        for (Iterator<String> i = k.keys(); i.hasNext(); ) {
            String key = i.next();
            if (!java.util.Arrays.asList(CLASSIC_KEYS).contains(key)) continue;
            Object x = k.opt(key), was = old.getAll().get(key);
            // Same kind as what is there, or the classic home would fail reading it.
            if (x instanceof Boolean && (was == null || was instanceof Boolean)) o.putBoolean(key, (Boolean) x);
            else if (x instanceof Integer && (was == null || was instanceof Integer)) o.putInt(key, (Integer) x);
            else if (x instanceof String && (was == null || was instanceof String)) o.putString(key, (String) x);
        }
        o.apply();
    }

    // ---- ready-made sets ----

    /** Quotidien, Cinéma, Nuit: a few settings at once; the others stay as they are. */
    static Map<Option, String> set(String name) {
        Map<Option, String> m = new LinkedHashMap<>();
        boolean cinema = "cinema".equals(name), night = "nuit".equals(name);
        m.put(Vision.PROFILE, cinema ? "cinematique" : "equilibre");
        m.put(Vision.SCENE, cinema ? "nebuleuse" : night ? Scenes.NONE : "prisme");
        m.put(Vision.LIGHT, night ? "discret" : "normal");
        m.put(Vision.BAR_STYLE, cinema ? "horizon" : night ? "trait" : "lentille");
        m.put(Vision.BAR_PLACE, cinema ? "bas" : "droite");
        m.put(Vision.NIGHT, night ? Option.ON : Option.OFF);
        m.put(Vision.AMBIENT, cinema ? "cinema" : night ? "noir" : "horloge");
        return m;
    }

    static void use(Context c, String name) {
        SharedPreferences.Editor e = Vision.prefs(c).edit();
        for (Map.Entry<Option, String> x : set(name).entrySet()) e.putString(x.getKey().key, x.getValue());
        e.apply();
    }

    /** Every Vision setting back to its original value. The favourites and the classic home stay as they are. */
    static void reset(Context c) {
        SharedPreferences.Editor e = Vision.prefs(c).edit();
        for (String k : new TreeSet<>(Vision.prefs(c).getAll().keySet())) for (Option o : Vision.all()) if (o.key.equals(k)) e.remove(k);
        e.apply();
        Vision.setCinema(c, false);
        SafetyNet.forgive(c);
    }
}
