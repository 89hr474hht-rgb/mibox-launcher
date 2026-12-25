package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The sleep screen as chosen in Settings → Veille. Always mostly black, and everything on it moves a little each
 * minute, so that nothing stays on the same pixels of an OLED panel. The clock alone is the older OledClockView, with
 * its own choices.
 */
final class AmbientView extends FrameLayout {
    private static final float[][] DRIFT = {{0, 0}, {26, 10}, {48, -6}, {30, -18}, {0, -12}, {-28, -20}, {-46, 2}, {-24, 14}};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final String kind;
    private SceneView scene;
    private LinearLayout box;
    private TextView clock, title, artist;
    private ImageView art;

    AmbientView(Context c) {
        super(c);
        setBackgroundColor(Vision.BLACK);
        kind = Vision.get(c, Vision.AMBIENT);
        if ("noir".equals(kind)) return;
        if ("horloge".equals(kind)) {
            addView(new OledClockView(c));
            return;
        }
        String s = "lignes".equals(kind) ? "lignes" : "bulles".equals(kind) ? "bulles" : "particules".equals(kind) ? "noir"
                : "cinema".equals(kind) ? "prisme" : null;
        if (s != null && !"performance".equals(Vision.get(c, Vision.PROFILE))) {
            Scenes.Scene of = Scenes.find("noir".equals(s) ? "lignes" : s);
            scene = new SceneView(c, 640, 360);
            scene.show(new SceneView.Look(s, of.colors, "noir".equals(s) ? 1 : 0, Vision.moves(c) ? 0.5f : 0f, "cinema".equals(kind) ? 0.7f : "noir".equals(s) ? 1f : 0.55f, 15));
            addView(scene, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        boolean playing = "lecture".equals(kind);
        art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(Vision.px(c, 150), Vision.px(c, 150));
        ap.bottomMargin = Vision.px(c, 18);
        box.addView(art, ap);
        title = Vision.text(c, "", 24, 0xCCF6F4EF, true);
        artist = Vision.text(c, "", 16, 0x8CF6F4EF, false);
        artist.setPadding(0, Vision.px(c, 6), 0, Vision.px(c, 18));
        box.addView(title);
        box.addView(artist);
        clock = Vision.text(c, "", playing ? 22 : 40, playing ? 0x80F6F4EF : 0x9EF6F4EF, false);
        Typeface face = UiFonts.clock(c, Vision.get(c, Vision.FACE));
        if (face != null) clock.setTypeface(face);
        box.addView(clock);
        LayoutParams bp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                playing ? Gravity.CENTER : Gravity.BOTTOM | Gravity.START);
        if (!playing) bp.setMargins(Vision.px(c, 110), 0, 0, Vision.px(c, 60));
        addView(box, bp);
    }

    private final Runnable minute = this::minute;

    private void minute() {
        Date now = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.FRANCE).format(now));
        NowPlaying.Track t = "lecture".equals(kind) ? NowPlaying.read(getContext()) : null;
        title.setText(t == null ? "" : t.title);
        artist.setText(t == null ? "" : t.artist);
        title.setVisibility(t == null ? GONE : VISIBLE);
        artist.setVisibility(t == null ? GONE : VISIBLE);
        art.setVisibility(t == null || t.art == null ? GONE : VISIBLE);
        art.setImageBitmap(t == null ? null : t.art);
        art.setAlpha(0.6f);
        float[] d = DRIFT[(int) (System.currentTimeMillis() / 60_000 % DRIFT.length)];
        float k = Vision.dp(getContext());
        box.setTranslationX(d[0] * k);
        box.setTranslationY(d[1] * k);
        long left = 60_000 - System.currentTimeMillis() % 60_000;
        // A new song should not wait for the next minute.
        main.postDelayed(minute, "lecture".equals(kind) ? Math.min(left, 10_000) : left);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (scene != null) scene.resume();
        if (box != null) minute();
    }

    @Override
    protected void onDetachedFromWindow() {
        main.removeCallbacks(minute);
        if (scene != null) scene.pause();
        super.onDetachedFromWindow();
    }
}
