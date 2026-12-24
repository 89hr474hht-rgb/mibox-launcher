package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;

/**
 * The small sheet for one channel (long press on OK): add to Favoris or take it out, hide it from every list, and
 * play one of its other versions (HD, SD…) when the panel has several. A channel shown on a shelf stands for all its
 * versions: Favoris applies to the version already in Favoris when there is one, Masquer hides every version.
 */
final class ChannelOptions {
    private ChannelOptions() {
    }

    static void show(Activity a, Item item, List<Item> versions, Consumer<Item> play, Runnable changed) {
        show(a, item, versions, play, changed, null);
    }

    /**
     * moved, when given, is told after the channel moved among Favoris (Monter, Descendre, En premier): the sheet
     * stays open, so OK again moves it on, and the list behind follows.
     */
    static void show(Activity a, Item item, List<Item> versions, Consumer<Item> play, Runnable changed,
                     Consumer<String> moved) {
        Channels chs = Channels.get(a);
        if (chs == null) return;
        Item target = item;
        for (Item v : versions) if (chs.starred(v.id)) target = v;
        Item fav = target;
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_group);
        ((TextView) d.findViewById(R.id.dialog_title)).setText(LivePage.display(a, item));
        TextView sub = d.findViewById(R.id.dialog_sub);
        sub.setText(R.string.channel_options_sub);
        sub.setVisibility(View.VISIBLE);
        LinearLayout body = d.findViewById(R.id.dialog_body);
        boolean starred = chs.starred(fav.id);
        TextView first = GroupOptions.action(a, body, starred ? R.drawable.ic_star : R.drawable.ic_star_line,
                a.getString(starred ? R.string.channel_unstar : R.string.channel_star), () -> {
                    chs.setStarred(fav, !starred);
                    d.dismiss();
                    changed.run();
                });
        if (moved != null) {
            LinearLayout moves = new LinearLayout(a);
            moves.setOrientation(LinearLayout.VERTICAL);
            body.addView(moves);
            fillMoves(a, chs, fav, moves, moved);
        }
        int n = 1;
        for (Item v : versions) {
            n++;
            if (v.id.equals(item.id)) continue;
            String label = v.tag.isEmpty() ? a.getString(R.string.channel_play_version_n, n - 1)
                    : a.getString(R.string.channel_play_version, v.tag);
            GroupOptions.action(a, body, R.drawable.ic_play, label, () -> {
                d.dismiss();
                play.accept(v);
            });
        }
        int own = Channels.number(a, item.id);
        GroupOptions.action(a, body, R.drawable.ic_keypad, own > 0 ? a.getString(R.string.number_change, own)
                : a.getString(R.string.number_set), () -> {
                    d.dismiss();
                    askNumber(a, chs, item, own, changed);
                });
        int shift = chs.shiftMinutes(item.id);
        GroupOptions.action(a, body, R.drawable.ic_guide, shift == 0 ? a.getString(R.string.guide_shift_channel)
                : a.getString(R.string.guide_shift_value, shiftText(a, shift)), () -> {
                    d.dismiss();
                    askShift(a, chs, item, changed);
                });
        GroupOptions.action(a, body, R.drawable.ic_hide, a.getString(R.string.channel_hide), () -> {
            for (Item v : versions) chs.setHidden(v, true);
            if (versions.isEmpty()) chs.setHidden(item, true);
            d.dismiss();
            changed.run();
        });
        d.show();
        first.requestFocus();
    }

    /** The family's own number for a channel; empty and OK gives back the number it had. */
    static void askNumber(Activity a, Channels chs, Item item, int own, Runnable changed) {
        List<Item> all = Access.of(a).all(Xtream.Section.LIVE);
        NumberPad.ask(a, LivePage.display(a, item), own, n -> {
            if (n == 0) return a.getString(R.string.number_hint);
            Item had = all == null ? null : Dial.find(all, x -> Channels.number(a, x.id), n);
            return had == null || had.id.equals(item.id) ? a.getString(R.string.pad_hint)
                    : a.getString(R.string.number_taken, LivePage.display(a, had));
        }, n -> {
            if (n == own) return;
            chs.setNumber(item.id, n);
            Notice.show(a, n == 0 ? a.getString(R.string.number_removed)
                    : a.getString(R.string.number_done, LivePage.display(a, item), n), true);
            changed.run();
        });
    }

    private static final int[] SHIFTS = {-120, -60, -30, 0, 30, 60, 120};

    /** Moves one channel's programme times, for a channel announced too early or too late. */
    static void askShift(Activity a, Channels chs, Item item, Runnable changed) {
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_group);
        ((TextView) d.findViewById(R.id.dialog_title)).setText(LivePage.display(a, item));
        ((TextView) d.findViewById(R.id.dialog_sub)).setText(R.string.guide_shift_sub);
        LinearLayout body = d.findViewById(R.id.dialog_body);
        int now = chs.shiftMinutes(item.id);
        View focus = null;
        for (int m : SHIFTS) {
            TextView t = GroupOptions.action(a, body, m == now ? R.drawable.ic_check : R.drawable.ic_guide,
                    shiftText(a, m), () -> {
                        chs.setShift(item.id, m);
                        d.dismiss();
                        changed.run();
                    });
            if (m == now || (focus == null && m == 0)) focus = t;
        }
        d.show();
        focus.requestFocus();
    }

    static String shiftText(Activity a, int minutes) {
        if (minutes == 0) return a.getString(R.string.guide_shift_none);
        return a.getString(minutes > 0 ? R.string.guide_shift_plus : R.string.guide_shift_minus,
                Players.duration(Math.abs(minutes) * 60_000L));
    }

    /** Monter, Descendre and En premier, for a channel added to Favoris by hand; rebuilt after each move. */
    private static void fillMoves(Activity a, Channels chs, Item fav, LinearLayout moves, Consumer<String> moved) {
        moves.removeAllViews();
        int at = chs.starredIndex(fav.id), count = chs.starredItems().size();
        if (at < 0 || count < 2) return;
        Consumer<Integer> to = place -> {
            chs.moveStarred(fav.id, place);
            moved.accept(fav.id);
            View focused = moves.findFocus();
            int keep = focused == null ? -1 : moves.indexOfChild(focused);
            fillMoves(a, chs, fav, moves, moved);
            // OK again on the same action keeps moving the channel; at the end of the list the focus goes to the next one.
            if (moves.getChildCount() > 0) moves.getChildAt(Math.max(0, Math.min(keep, moves.getChildCount() - 1))).requestFocus();
        };
        if (at > 0) GroupOptions.action(a, moves, R.drawable.ic_move_up, a.getString(R.string.channel_move_up),
                () -> to.accept(chs.starredIndex(fav.id) - 1));
        if (at < count - 1) GroupOptions.action(a, moves, R.drawable.ic_move_down, a.getString(R.string.channel_move_down),
                () -> to.accept(chs.starredIndex(fav.id) + 1));
        if (at > 1) GroupOptions.action(a, moves, R.drawable.ic_move_top, a.getString(R.string.channel_move_first),
                () -> to.accept(0));
    }
}
