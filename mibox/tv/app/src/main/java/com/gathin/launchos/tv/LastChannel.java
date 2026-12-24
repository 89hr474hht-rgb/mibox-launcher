package com.gathin.launchos.tv;

/**
 * The channel to go back to. One crossed while zapping is not one that was being watched: a channel counts once it
 * has been on for {@link #WATCHED_MS}. Pure, tested on the JVM.
 */
final class LastChannel {
    static final long WATCHED_MS = 5000;

    private Item now, before;
    private long since;

    /** c starts playing at nowMs. asked: the family asked for the channel before, so the two swap whatever the time. */
    void playing(Item c, long nowMs, boolean asked) {
        if (now != null && now.id.equals(c.id)) return;
        if (now != null && (asked || nowMs - since >= WATCHED_MS)) before = now;
        now = c;
        since = nowMs;
    }

    /** Null when there is none, or when it is the one playing (zapped away and back). */
    Item before() {
        return before == null || (now != null && now.id.equals(before.id)) ? null : before;
    }

    void clear() {
        now = null;
        before = null;
    }
}
