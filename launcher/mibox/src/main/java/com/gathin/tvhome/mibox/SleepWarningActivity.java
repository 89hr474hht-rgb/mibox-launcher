package com.gathin.tvhome.mibox;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.gathin.launchos.design.Motion;

/**
 * The sleep timer's last minute, opened over whatever is playing: a chip at the top counts down, and the screen asks
 * whether to add 30 minutes (focused, so one press of OK keeps watching) or to sleep now. Back stops the timer. At zero
 * the box goes to sleep. It ticks once a second only while it is open.
 */
public final class SleepWarningActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView time;
    private final Runnable tick = this::tick;
    private boolean sleeping;
    /** The volume before the fade, -1 while there is none. */
    private int before = -1;
    private static final String FADE_FROM = "fade_from";
    private static final long FADE_MS = 30_000;

    /** The volume of the last half minute, going down with it; kept aside so it always comes back. */
    private void fade(long left) {
        if (left > FADE_MS || left <= 0 || !Vision.on(this, Vision.FADE)) return;
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        if (am == null || am.isVolumeFixed()) return;
        int music = android.media.AudioManager.STREAM_MUSIC;
        if (before < 0) {
            before = am.getStreamVolume(music);
            VolumeBar.quiet = true;
            Vision.prefs(this).edit().putInt(FADE_FROM, before).commit();
        }
        am.setStreamVolume(music, faded(before, left), 0);
    }

    /** From the full volume at thirty seconds to a whisper at the end. */
    static int faded(int from, long left) {
        return Math.min(from, Math.round(from * Math.max(0, left) / (float) FADE_MS));
    }

    private void unfade() {
        before = -1;
        restoreVolume(this);
    }

    /** Puts the volume back after a fade; also at the next start, should the process have ended in the middle. */
    static void restoreVolume(android.content.Context c) {
        int was = Vision.prefs(c).getInt(FADE_FROM, -1);
        if (was >= 0) {
            android.media.AudioManager am = c.getSystemService(android.media.AudioManager.class);
            VolumeBar.quiet = true;
            if (am != null) am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, was, 0);
            Vision.prefs(c).edit().remove(FADE_FROM).commit();
        }
        // The system tells of the last change a moment later.
        new Handler(Looper.getMainLooper()).postDelayed(() -> VolumeBar.quiet = false, 1500);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!SleepTimer.active(this)) {
            finish();
            return;
        }
        setContentView(R.layout.mibox_activity_sleep);
        UiFonts.apply(findViewById(R.id.mibox_sleep_root));
        time = findViewById(R.id.mibox_sleep_time);
        ((TextView) findViewById(R.id.mibox_sleep_sub)).setText(R.string.mibox_sleep_sub);
        View add = findViewById(R.id.mibox_sleep_add);
        add.setOnClickListener(v -> {
            SleepTimer.extend(this, SleepTimer.ADD_MS);
            if (before >= 0) unfade();
            close();
        });
        findViewById(R.id.mibox_sleep_now).setOnClickListener(v -> sleep());
        add.requestFocus();

        View root = findViewById(R.id.mibox_sleep_root), panel = findViewById(R.id.mibox_sleep_panel);
        View chip = findViewById(R.id.mibox_sleep_chip);
        float d = getResources().getDisplayMetrics().density;
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(Motion.MEDIUM).start();
        panel.setScaleX(0.94f);
        panel.setScaleY(0.94f);
        panel.animate().scaleX(1f).scaleY(1f).setDuration(Motion.LONG).setInterpolator(Motion.ENTER).start();
        chip.setTranslationY(-40 * d);
        chip.animate().translationY(0f).setDuration(Motion.LONG).setInterpolator(Motion.ENTER).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        tick();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        // Left for another app, or put to sleep by the alarm itself: the volume never stays down.
        if (before >= 0 && !sleeping) {
            android.os.PowerManager pm = getSystemService(android.os.PowerManager.class);
            handler.postDelayed(this::unfade, pm != null && pm.isInteractive() ? 300 : 3000);
        }
    }

    private void tick() {
        if (!SleepTimer.active(this)) {
            if (SleepTimer.endAt(this) == 0) {   // stopped or extended elsewhere
                if (before >= 0) unfade();
                finish();
                return;
            }
            sleep();
            return;
        }
        long left = SleepTimer.remaining(this);
        if (left > SleepTimer.WARN_MS + 5_000) {   // extended from elsewhere: not the last minute any more
            if (before >= 0) unfade();
            finish();
            return;
        }
        time.setText(SleepTimer.countdown(left));
        fade(left);
        handler.postDelayed(tick, Math.max(50, left % 1000 == 0 ? 1000 : left % 1000));
    }

    private void sleep() {
        handler.removeCallbacks(tick);
        sleeping = true;
        boolean slept = SleepTimer.sleepNow(this);
        // Back to its level once the box is asleep, so tomorrow starts as today did.
        if (before >= 0) handler.postDelayed(this::unfade, slept ? 3000 : 0);
        if (!slept) Toast.makeText(this, R.string.mibox_sleep_failed, Toast.LENGTH_LONG).show();
        finish();
    }

    private void close() {
        handler.removeCallbacks(tick);
        View root = findViewById(R.id.mibox_sleep_root);
        root.animate().alpha(0f).setDuration(Motion.MEDIUM).withEndAction(this::finish).start();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            SleepTimer.cancel(this);
            if (before >= 0) unfade();
            Toast.makeText(this, R.string.mibox_sleep_stopped, Toast.LENGTH_SHORT).show();
            close();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void finish() {
        // A11yPause: an app that refuses accessibility was behind; the helpers leave again.
        A11yPause.warningClosed(this, sleeping ? 1500 : 0);
        super.finish();
        overridePendingTransition(0, 0);
    }
}
