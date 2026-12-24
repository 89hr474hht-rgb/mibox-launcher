package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Minuterie: playback stops after a while, or at the end of the film, the episode or the programme on now. Kept for
 * the whole app, so it goes on from a channel to a film; never saved. The players ask it ({@link #due}) as they go,
 * nothing runs in the background. Main thread only.
 */
final class SleepTimer {
    static final int[] MINUTES = {15, 30, 45, 60, 90, 120};

    private static long endsAt;
    private static boolean atEnd;

    private SleepTimer() {
    }

    static void off() {
        endsAt = 0;
        atEnd = false;
    }

    static void in(long ms, long now) {
        endsAt = now + ms;
        atEnd = false;
    }

    /** At the end of the film or episode playing. */
    static void atEnd() {
        endsAt = 0;
        atEnd = true;
    }

    static boolean on() {
        return endsAt > 0 || atEnd;
    }

    static boolean stopsAtEnd() {
        return atEnd;
    }

    /** What is left, rounded up to the minute; 0 without a time. */
    static int minutesLeft(long now) {
        return endsAt <= 0 ? 0 : (int) Math.max(1, (endsAt - now + 59_999) / 60_000);
    }

    /** True once, when the time has come: the timer is off again. */
    static boolean due(long now) {
        if (endsAt <= 0 || now < endsAt) return false;
        off();
        return true;
    }

    /** The film ended: true when playback must stop there. The timer is off again. */
    static boolean endReached() {
        boolean stop = atEnd;
        if (stop) off();
        return stop;
    }

    static long now() {
        return SystemClock.elapsedRealtime();
    }

    /** "Minuterie : 24 min", or just its name while off. */
    static String label(Activity a) {
        if (atEnd) return a.getString(R.string.sleep_on, a.getString(R.string.sleep_at_end));
        int left = minutesLeft(now());
        return left > 0 ? a.getString(R.string.sleep_on, a.getString(R.string.sleep_minutes, left))
                : a.getString(R.string.sleep);
    }

    /**
     * The choices. endLabel: what the first one is called ("Fin du film"); endInMs: how long until then, -1 when only
     * the player knows (a film: it stops when it ends), null label for none.
     */
    static void ask(Activity a, String endLabel, long endInMs, Runnable closed) {
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_group);
        ((TextView) d.findViewById(R.id.dialog_title)).setText(R.string.sleep);
        TextView sub = d.findViewById(R.id.dialog_sub);
        sub.setText(on() ? label(a) : a.getString(R.string.sleep_sub));
        LinearLayout body = d.findViewById(R.id.dialog_body);
        View first = null;
        if (endLabel != null) {
            first = GroupOptions.action(a, body, atEnd ? R.drawable.ic_check : R.drawable.ic_moon, endLabel, () -> {
                if (endInMs < 0) atEnd();
                else in(endInMs, now());
                done(a, d, endLabel);
            });
        }
        // Two to a line: the whole sheet fits without scrolling.
        LinearLayout line = null;
        for (int i = 0; i < MINUTES.length; i++) {
            if (i % 2 == 0) {
                line = new LinearLayout(a);
                body.addView(line);
            }
            int m = MINUTES[i];
            String label = a.getString(R.string.sleep_minutes, m);
            TextView t = GroupOptions.action(a, line, R.drawable.ic_hourglass, label, () -> {
                in(m * 60_000L, now());
                done(a, d, label);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, t.getLayoutParams().height, 1);
            lp.topMargin = Ui.dp(a, 6);
            if (i % 2 == 1) lp.setMarginStart(Ui.dp(a, 6));
            t.setLayoutParams(lp);
            if (first == null) first = t;
        }
        if (on()) {
            GroupOptions.action(a, body, R.drawable.ic_trash, a.getString(R.string.sleep_off), () -> {
                off();
                d.dismiss();
                Notice.show(a, a.getString(R.string.sleep_is_off), true);
            });
        }
        d.setOnDismissListener(x -> closed.run());
        d.show();
        first.requestFocus();
    }

    private static void done(Activity a, Dialog d, String label) {
        d.dismiss();
        Notice.show(a, a.getString(R.string.sleep_set, label), true);
    }
}
