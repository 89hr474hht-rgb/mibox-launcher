package com.gathin.tvhome.mibox;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the family's home screen usable when something in it keeps failing. Three crashes within five minutes and
 * LaunchOS restarts in its Performance profile on plain black; three more and it goes back to the classic home. A
 * wallpaper that takes the whole process down (a graphics driver does that without any Java exception) is noticed
 * because it never got to say it was drawn: twice in a row and it is switched off.
 */
final class SafetyNet {
    static final long WINDOW_MS = 5 * 60_000L;
    static final int LIMIT = 3;
    private static final String CRASHES = "crashes", STAGE = "net_stage", TOLD = "net_told", DRAWING = "scene_drawing", LOST = "scene_lost";

    private SafetyNet() {
    }

    /** First thing in the process: puts right what the last runs left, then watches this one. */
    static void start(Context c) {
        SharedPreferences p = Vision.prefs(c);
        try {
            if (p.getBoolean(DRAWING, false)) {
                int lost = p.getInt(LOST, 0) + 1;
                SharedPreferences.Editor e = p.edit().putBoolean(DRAWING, false).putInt(LOST, lost);
                if (lost >= 2) e.putString(Vision.SCENE.key, Scenes.NONE).putInt(LOST, 0).putString(TOLD, "fond");
                e.commit();
            }
        } catch (RuntimeException e) {
            Logs.failed("SafetyNet.start", e);
        }
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                crashed(p, System.currentTimeMillis());
            } catch (RuntimeException ignored) {
                // Never stand in the way of the crash itself.
            }
            if (before != null) before.uncaughtException(t, e);
        });
    }

    private static void crashed(SharedPreferences p, long now) {
        List<Long> times = recent(p.getString(CRASHES, ""), now);
        times.add(now);
        SharedPreferences.Editor e = p.edit();
        if (times.size() >= LIMIT) {
            boolean again = p.getInt(STAGE, 0) > 0;
            e.putString(Vision.PROFILE.key, "performance").putString(Vision.SCENE.key, Scenes.NONE).putInt(STAGE, 1);
            if (again) e.putString(Vision.HOME.key, "classique");
            e.putString(TOLD, again ? "classique" : "performance");
            times.clear();
        }
        StringBuilder s = new StringBuilder();
        for (long t : times) s.append(t).append(' ');
        e.putString(CRASHES, s.toString()).commit();   // the process is ending: written now or never
    }

    /** The crashes of the last five minutes. A clock set back does not keep old ones alive. */
    static List<Long> recent(String stored, long now) {
        List<Long> out = new ArrayList<>();
        for (String s : stored.trim().split(" ")) {
            try {
                long t = Long.parseLong(s);
                if (t <= now && now - t < WINDOW_MS) out.add(t);
            } catch (NumberFormatException ignored) {
                // Empty or damaged: not a crash.
            }
        }
        return out;
    }

    /** What to tell the family once, or null. */
    static String message(Context c) {
        SharedPreferences p = Vision.prefs(c);
        String told = p.getString(TOLD, null);
        if (told == null) return null;
        p.edit().remove(TOLD).apply();
        switch (told) {
            case "fond":
                return "Le fond animé ne passe pas sur cette box. LaunchOS est revenu au noir pur.";
            case "classique":
                return "L’accueil s’est encore arrêté. LaunchOS est revenu à l’accueil classique.";
            default:
                return "L’accueil s’est arrêté plusieurs fois. LaunchOS est passé en profil Performance, sans fond animé.";
        }
    }

    /** Choosing a profile again by hand starts afresh. */
    static void forgive(Context c) {
        Vision.prefs(c).edit().remove(STAGE).remove(CRASHES).apply();
    }

    static void sceneStarting(Context c) {
        Vision.prefs(c).edit().putBoolean(DRAWING, true).commit();
    }

    static void sceneDrawn(Context c) {
        Vision.prefs(c).edit().putBoolean(DRAWING, false).putInt(LOST, 0).apply();
    }
}
