package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import com.gathin.launchos.design.Motion;

/**
 * The panel that comes in from the right of the home screen: volume, speaker, network, sleep timer, cinema mode, what
 * is playing, and the ways to the apps, the settings and sleep. Left and right change the value of the focused line.
 */
final class ControlCenter extends Dialog {
    private final Activity home;
    private final Runnable changed, apps;
    private LinearLayout panel, rows;
    private Row timer, volume, cinema;
    private Level level;
    private boolean leaving;

    ControlCenter(Activity home, Runnable changed, Runnable apps) {
        super(home, android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.home = home;
        this.changed = changed;
        this.apps = apps;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(home);
        root.setBackgroundColor(0x59000000);
        panel = new LinearLayout(home);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Edge.glass(home, 26, 0xF7101216));
        int p = Vision.px(home, 14);
        panel.setPadding(p, Vision.px(home, 18), p, p);
        View title = Vision.text(home, "Centre de contrôle", Vision.TITLE * 0.86f, Vision.IVORY, true);
        title.setPadding(p, Vision.px(home, 4), p, Vision.px(home, 12));
        panel.addView(title);
        ScrollView s = new ScrollView(home);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.setVerticalFadingEdgeEnabled(true);
        s.setFadingEdgeLength(Vision.px(home, 32));
        rows = new LinearLayout(home);
        rows.setOrientation(LinearLayout.VERTICAL);
        s.addView(rows);
        panel.addView(s);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Vision.px(home, 336), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        int m = Vision.px(home, 27);
        lp.setMargins(0, m, m, m);
        root.addView(panel, lp);
        setContentView(root);
        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setWindowAnimations(0);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        build();
        if (Vision.moves(home)) {
            root.setAlpha(0f);
            root.animate().alpha(1f).setDuration(200).start();
            panel.setTranslationX(60 * Vision.dp(home));
            panel.animate().translationX(0f).setDuration(320).setInterpolator(Motion.ENTER).start();
        }
    }

    private void build() {
        rows.removeAllViews();
        AudioOut out = AudioOut.read(home);
        level = new Level();
        level.setDuplicateParentStateEnabled(true);
        volume = add(new Row(home, R.drawable.mibox_ic_bt_speaker, "Volume", null, "")).under(level, 4);
        volume.click(() -> {
            AudioManager am = audio();
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
            values();
        });
        add(new Row(home, out.icon(), "Sortie audio", null, out.name)).click(() -> go(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        NetworkStatus n = NetworkStatus.read(home);
        add(new Row(home, n.ethernet ? R.drawable.mibox_sym_lan : R.drawable.mibox_sym_wifi, "Réseau", null,
                !n.online ? "Hors ligne" : n.internet ? n.ethernet ? "Câble" : "Wi-Fi" : "Sans Internet")).click(() -> go(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        timer = add(new Row(home, R.drawable.mibox_ic_timer, "Minuterie", null, ""));
        timer.click(() -> step(1));
        cinema = add(new Row(home, R.drawable.mibox_tile_eye, "Mode Ciné", null, ""));
        cinema.click(() -> {
            Vision.setCinema(home, !Vision.cinema(home));
            values();
            changed.run();
        });
        NowPlaying.Track t = NowPlaying.read(home);
        if (t != null) {
            add(new Row(home, t.playing ? R.drawable.mibox_ic_pause : R.drawable.mibox_ic_play, t.title, t.artist, "")).click(() -> {
                t.toggle(home);
                panel.postDelayed(() -> {
                    int at = rows.indexOfChild(rows.getFocusedChild());
                    build();
                    if (at >= 0 && at < rows.getChildCount()) rows.getChildAt(at).requestFocus();
                }, 400);
            });
        }
        int waiting = Vision.cinema(home) ? 0 : NowPlaying.waiting();
        if (waiting > 0) add(new Row(home, R.drawable.mibox_sym_new_releases, "Notifications", null, String.valueOf(waiting)).info());
        add(new Row(home, R.drawable.mibox_sym_grid_view, "Toutes les applis", null, "")).click(() -> {
            leave();
            apps.run();
        });
        add(new Row(home, R.drawable.mibox_ic_tune, "Réglages LaunchOS", null, "")).click(() -> go(new Intent(home, VisionSettingsActivity.class)));
        add(new Row(home, R.drawable.mibox_sym_settings, "Réglages Android", null, "")).click(() -> go(new Intent(Settings.ACTION_SETTINGS)));
        add(new Row(home, R.drawable.mibox_ic_bedtime, "Mettre en veille", null, "")).click(() -> {
            leave();
            if (!RemoteKeysService.sleep()) Toast.makeText(home, R.string.mibox_sleep_failed, Toast.LENGTH_LONG).show();
        });
        values();
        rows.getChildAt(0).requestFocus();
    }

    private Row add(Row r) {
        r.setMinimumHeight(Vision.px(home, 46));   // the nine usual lines fit without scrolling
        rows.addView(r);
        return r;
    }

    private AudioManager audio() {
        return home.getSystemService(AudioManager.class);
    }

    private void values() {
        AudioManager am = audio();
        int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean mute = am.isStreamMute(AudioManager.STREAM_MUSIC);
        volume.value(am.isVolumeFixed() ? "Réglé par la télé" : mute ? "Muet" : Math.round(100f * v / max) + " %");
        level.set(mute ? 0 : (float) v / max);
        // The arrows say what left and right do here.
        timer.value("\u2039  " + (SleepTimer.active(home) ? SleepTimer.duration(SleepTimer.remaining(home)) : "Arrêtée") + "  \u203A");
        cinema.toggle(Vision.cinema(home));
    }

    /** The next or previous length of the timer; before the first and after the last, off. */
    private void step(int by) {
        int[] c = SleepTimer.CHOICES;
        int now = -1;
        if (SleepTimer.active(home)) {
            long left = SleepTimer.remaining(home);
            for (int i = 0; i < c.length; i++) if (left <= c[i] * 60_000L && now < 0) now = i;
            if (now < 0) now = c.length - 1;
        }
        int to = now + by;
        if (to < -1) to = c.length - 1;
        if (to == -1 || to >= c.length) SleepTimer.cancel(home);
        else SleepTimer.start(home, c[to] * 60_000L);
        values();
        changed.run();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean side = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (side) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                int by = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
                if (volume.hasFocus()) {
                    audio().adjustStreamVolume(AudioManager.STREAM_MUSIC, by < 0 ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_RAISE, 0);
                    values();
                } else if (timer.hasFocus()) {
                    step(by);
                }
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP) leave();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void go(Intent i) {
        leave();
        try {
            home.startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(home, R.string.mibox_screen_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void leave() {
        if (leaving) return;
        leaving = true;
        changed.run();
        if (!Vision.moves(home)) {
            dismiss();
            return;
        }
        ((View) panel.getParent()).animate().alpha(0f).setDuration(180).withEndAction(this::dismiss).start();
        panel.animate().translationX(40 * Vision.dp(home)).setDuration(180).setInterpolator(Motion.MOVE).start();
    }

    private final class Level extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float v;

        Level() {
            super(home);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        void set(float x) {
            v = x;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), r = h / 2;
            boolean lit = false;
            for (int s : getDrawableState()) lit |= s == android.R.attr.state_focused;
            p.setColor(lit ? 0x40101216 : 0x33FFFFFF);
            c.drawRoundRect(0, 0, getWidth(), h, r, r, p);
            p.setColor(lit ? 0xFF101216 : Vision.accent(home));
            if (v > 0) c.drawRoundRect(0, 0, Math.max(h, getWidth() * v), h, r, r, p);
        }
    }
}
