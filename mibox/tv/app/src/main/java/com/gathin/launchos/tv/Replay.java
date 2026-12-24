package com.gathin.launchos.tv;

/**
 * "Depuis le début": the programme on now, played from the provider's recording. The recording is asked for by the
 * minute, so going back or on, or starting again after a cut, asks for it from another minute. Pure.
 */
final class Replay {
    final Epg.Programme programme;
    /** Where in the programme the recording now playing starts, in ms (whole minutes). */
    private long offset;

    Replay(Epg.Programme programme) {
        this.programme = programme;
    }

    /** The provider keeps this channel, and the programme started within what it keeps. */
    static boolean possible(Item channel, Epg.Programme p, long nowSec) {
        return channel != null && p != null && channel.archiveDays > 0 && p.start < nowSec
                && nowSec - p.start < channel.archiveDays * 86_400L;
    }

    /** Where the family is in the programme, the player being at position in the recording. */
    long at(long position) {
        return offset + Math.max(0, position);
    }

    /**
     * Asks again from there; false when that is the present: the live channel shows it. nowSec: the time, as only
     * what was broadcast exists.
     */
    boolean moveTo(long ms, long nowSec) {
        if (ms / 1000 + programme.start >= nowSec - 60) return false;
        offset = Math.max(0, ms) / 60_000 * 60_000;
        return true;
    }

    int startMinute() {
        return (int) (offset / 60_000);
    }

    /** What is left of the programme from there, in minutes, with one more for a recording that starts early. */
    int minutes() {
        long left = (programme.end - programme.start) - offset / 1000;
        return (int) Math.max(1, (left + 59) / 60 + 1);
    }
}
