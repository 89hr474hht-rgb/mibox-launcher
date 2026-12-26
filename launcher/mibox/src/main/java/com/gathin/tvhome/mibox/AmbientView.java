package com.gathin.tvhome.mibox;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The sleep screen as chosen in Settings → Écran de veille: the home's own wallpaper, much
 * darker and slower, with the date, the time and what is playing. Always mostly black, and the words go to another
 * corner every two minutes, out and back in, so that nothing stays on the same pixels of an OLED panel. After twenty
 * minutes the wallpaper goes out for good: the clock alone stays, on black, and the graphics chip rests. The clock
 * alone from the start is the older OledClockView, with its own choices.
 */
final class AmbientView extends FrameLayout {
    /** Where the words stand in turn, as shares of the room they leave: no two in a row on the same side. */
    private static final float[][] PLACES = {{0, 1}, {1, 0.9f}, {0.06f, 0.08f}, {0.94f, 0.16f}, {0.5f, 0.55f}, {0.1f, 0.62f}, {1, 0.5f}};
    private static final long REST_MS = 20 * 60_000L, FADE_MS = 1100;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final String kind;
    private SceneView scene;
    private LinearLayout box;
    private ClockView clock;
    private TextView date, title, artist;
    private ImageView art;
    private int place;

    AmbientView(Context c) {
        super(c);
        setBackgroundColor(Vision.BLACK);
        kind = Vision.get(c, Vision.AMBIENT);
        if ("noir".equals(kind)) return;
        if ("horloge".equals(kind)) {
            addView(new OledClockView(c));
            return;
        }
        SceneView.Look l = Light.ON ? null : look(c);
        if (l != null && !"performance".equals(Vision.get(c, Vision.PROFILE))) {
            scene = new SceneView(c, 640, 360);
            scene.show(l);
            addView(scene, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        // Dimmer from ten in the evening to seven, when that is asked for.
        box.setAlpha(level());
        date = Vision.text(c, "", Vision.HEADING, 0xB8F6F4EF, false);
        date.setPadding(0, 0, 0, Vision.px(c, 14));
        box.addView(date);
        clock = new ClockView(c, "lecture".equals(kind) ? 56 : 104, Vision.IVORY);
        box.addView(clock);
        LinearLayout song = new LinearLayout(c);
        song.setGravity(Gravity.CENTER_VERTICAL);
        int side = Vision.px(c, "lecture".equals(kind) ? 132 : 56);
        art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setBackground(Edge.glass(c, 10, 0xFF14171D));
        art.setClipToOutline(true);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(side, side);
        ap.setMarginEnd(Vision.px(c, 16));
        song.addView(art, ap);
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        title = Vision.text(c, "", Vision.HEADING, Vision.IVORY, true);
        artist = Vision.text(c, "", Vision.BODY, Vision.IVORY_2, false);
        title.setMaxWidth(Vision.px(c, 420));
        artist.setMaxWidth(Vision.px(c, 420));
        artist.setPadding(0, Vision.px(c, 5), 0, 0);
        words.addView(title);
        words.addView(artist);
        song.addView(words);
        song.setPadding(0, Vision.px(c, 26), 0, 0);
        box.addView(song);
        LayoutParams bp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int x = Vision.px(c, 72), y = Vision.px(c, 54);
        bp.setMargins(x, y, x, y);
        addView(box, bp);
    }

    private SceneView.Look look(Context c) {
        float pace = Vision.moves(c) ? 0.35f : 0f;
        if ("vision".equals(kind)) {
            SceneView.Look own = Vision.look(c, 0);
            return own == null ? null : new SceneView.Look(own.scene, own.colors, own.effect, Math.min(pace, own.speed), 0.42f, 12);
        }
        String s = "lignes".equals(kind) ? "lignes" : "bulles".equals(kind) ? "bulles" : "particules".equals(kind) ? "noir"
                : "cinema".equals(kind) ? "prisme" : null;
        if (s == null) return null;
        boolean dust = "noir".equals(s);
        return new SceneView.Look(s, Scenes.find(dust ? "lignes" : s).colors, dust ? 1 : 0, pace, "cinema".equals(kind) ? 0.6f : dust ? 0.9f : 0.5f, 12);
    }

    private float level() {
        return DreamSettings.nightDim(getContext()) && Vision.night(Vision.hour(), 22, 7) ? 0.5f : 0.86f;
    }

    private final Runnable minute = this::minute, rest = this::rest;

    private void minute() {
        main.removeCallbacks(minute);
        long now = System.currentTimeMillis();
        int next = (int) (now / 120_000 % PLACES.length);
        if (next != place && getWidth() > 0) {
            place = next;
            box.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
                write();
                stand();
                box.animate().alpha(level()).setDuration(FADE_MS).start();
            }).start();
        } else {
            write();
        }
        long left = 60_000 - now % 60_000;
        // A new song should not wait for the next minute.
        main.postDelayed(minute, Math.min(left + 30, 10_000));
    }

    private void write() {
        Date now = new Date();
        clock.set(new SimpleDateFormat("HH:mm", Locale.FRANCE).format(now));
        String day = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(now);
        date.setText(day.substring(0, 1).toUpperCase(Locale.FRANCE) + day.substring(1));
        NowPlaying.Track t = NowPlaying.read(getContext());
        if (t != null && !t.playing && !"lecture".equals(kind)) t = null;   // a film left on pause is not music
        ((View) title.getParent().getParent()).setVisibility(t == null ? GONE : VISIBLE);
        if (t == null) return;
        title.setText(t.title);
        artist.setText(t.artist);
        art.setVisibility(t.art == null ? GONE : VISIBLE);
        art.setImageBitmap(t.art);
    }

    private void stand() {
        LayoutParams p = (LayoutParams) box.getLayoutParams();
        float w = getWidth() - 2 * p.leftMargin - box.getMeasuredWidth(), h = getHeight() - 2 * p.topMargin - box.getMeasuredHeight();
        box.setTranslationX(Math.max(0, w) * PLACES[place][0]);
        box.setTranslationY(Math.max(0, h) * PLACES[place][1]);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (box != null) stand();
    }

    /** The wallpaper has been seen: from here on it is only light on the panel and heat in the box. */
    private void rest() {
        if (scene != null) scene.animate().alpha(0f).setDuration(4000).withEndAction(scene::pause).start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (box == null) return;
        place = (int) (System.currentTimeMillis() / 120_000 % PLACES.length);
        write();
        main.postDelayed(minute, 1000);
        if (scene != null) {
            scene.resume();
            main.postDelayed(rest, REST_MS);
        }
        if (Vision.moves(getContext())) {
            for (View v : new View[]{scene, box}) {
                if (v == null) continue;
                float to = v.getAlpha();
                v.setAlpha(0f);
                v.animate().alpha(to).setDuration(v == box ? 1400 : 2600).start();
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        main.removeCallbacksAndMessages(null);
        if (scene != null) scene.pause();
        super.onDetachedFromWindow();
    }
}
