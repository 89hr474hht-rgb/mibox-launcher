package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.C;

/**
 * The sheet over a channel playing full screen (OK held, or the Menu key): everything the Xiaomi remote has no key
 * for. The number pad, the channel before, the programme from its start, the audio track and subtitles, the timer
 * and Favoris. Main thread only.
 */
final class LiveSheet {
    private LiveSheet() {
    }

    static void show(Activity a, LivePlayer live, Item c) {
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_group);
        ((TextView) d.findViewById(R.id.dialog_title)).setText(LivePage.display(a, c));
        TextView sub = d.findViewById(R.id.dialog_sub);
        Epg.Programme now = live.onNow();
        sub.setText(now == null ? a.getString(R.string.live_no_guide) : now.title);
        sub.setMaxLines(1);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout body = d.findViewById(R.id.dialog_body);
        View first = null;
        if (live.replaying()) {
            first = GroupOptions.action(a, body, R.drawable.ic_live, a.getString(R.string.replay_live), () -> {
                d.dismiss();
                live.toLive();
            });
        } else if (live.canReplay()) {
            first = GroupOptions.action(a, body, R.drawable.ic_restart, a.getString(R.string.replay_start), () -> {
                d.dismiss();
                live.fromStart();
            });
        }
        View pad = GroupOptions.action(a, body, R.drawable.ic_keypad, a.getString(R.string.pad_title), () -> {
            d.dismiss();
            NumberPad.ask(a, a.getString(R.string.pad_title), 0, n -> {
                if (n == 0) return a.getString(R.string.pad_hint);
                Item found = live.numbered(n);
                return found == null ? a.getString(R.string.pad_none) : LivePage.display(a, found);
            }, live::tuneTo);
        });
        GroupOptions.action(a, body, R.drawable.ic_history, a.getString(R.string.live_previous), () -> {
            d.dismiss();
            live.before();
        });
        GroupOptions.action(a, body, R.drawable.ic_audio, a.getString(R.string.osd_audio), () -> {
            d.dismiss();
            if (live.player() != null) TrackSheet.show(a, live.player(), C.TRACK_TYPE_AUDIO, () -> { });
        });
        GroupOptions.action(a, body, R.drawable.ic_subtitles, a.getString(R.string.osd_subs), () -> {
            d.dismiss();
            if (live.player() != null) TrackSheet.show(a, live.player(), C.TRACK_TYPE_TEXT, () -> { });
        });
        GroupOptions.action(a, body, R.drawable.ic_moon, SleepTimer.label(a), () -> {
            d.dismiss();
            long left = now == null || live.replaying() ? -1 : now.end * 1000 - System.currentTimeMillis();
            SleepTimer.ask(a, left > 0 ? a.getString(R.string.sleep_end_programme) : null, left, () -> { });
        });
        Channels chs = Channels.get(a);
        if (chs != null) {
            boolean starred = chs.starred(c.id);
            GroupOptions.action(a, body, starred ? R.drawable.ic_star : R.drawable.ic_star_line,
                    a.getString(starred ? R.string.channel_unstar : R.string.channel_star), () -> {
                        chs.setStarred(c, !starred);
                        d.dismiss();
                        Notice.show(a, a.getString(starred ? R.string.live_unstarred : R.string.live_starred), true);
                    });
        }
        d.show();
        (first != null ? first : pad).requestFocus();
    }
}
