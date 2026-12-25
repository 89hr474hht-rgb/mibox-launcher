package com.gathin.launchos.tv;

import android.content.Context;

/** How far a title was watched, and what to say about it on its card: "Reste 45 min", "S1 · É3 · reste 20 min". */
final class Watched {
    static final Watched NOTHING = new Watched(0, "");

    /** From 0 (not started, or nothing to go on with) to 1. */
    final float part;
    final String text;

    private Watched(float part, String text) {
        this.part = part;
        this.text = text;
    }

    /** A film, an episode, or the episode a series was left at. h: null when no account is saved. */
    static Watched of(Context c, History h, Item i) {
        if (h == null || i.kind == Item.Kind.LIVE) return NOTHING;
        String[] last = i.kind == Item.Kind.SERIES ? h.lastEpisode(i.id) : null;
        if (i.kind == Item.Kind.SERIES && last == null) return NOTHING;
        History.Entry e = last != null ? h.resumeEntry(Item.Kind.EPISODE, last[0]) : h.resumeEntry(i.kind, i.id);
        float part = e == null ? 0 : part(e.position, e.duration);
        String left = part <= 0 ? "" : c.getString(R.string.card_left, Players.duration(e.duration - e.position));
        if (last == null) return new Watched(part, left);
        String episode = last[1].isEmpty() || last[2].isEmpty() || last[2].equals("0") ? ""
                : c.getString(R.string.card_episode, last[1], last[2]);
        return new Watched(part, Ui.meta(episode, part > 0 ? left : last[3].isEmpty() ? "" : c.getString(R.string.card_seen)));
    }

    /** A sliver at least, so a title barely started shows it was. Pure. */
    static float part(long position, long duration) {
        return position <= 0 || duration <= 0 ? 0 : Math.max(0.04f, Math.min(1f, position / (float) duration));
    }
}
