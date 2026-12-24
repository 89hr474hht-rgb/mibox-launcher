package com.gathin.launchos.tv;

/**
 * When a live channel that stopped is asked for again, and when to give up. Pure, tested on the JVM.
 *
 * <p>Many accounts allow one connection at a time, and the provider needs a few seconds to see that the last one is
 * closed: asking again at once is refused, and asking again and again keeps the account busy. So the waits grow, and
 * the caller closes the stream before waiting. A channel that never played is also asked for in the other format
 * (MPEG-TS or HLS); one that was playing keeps its format, and more tries, as the format is not what failed.
 */
final class Relaunch {
    /** What to do next: wait that long then ask again, in the other format or not; or stop trying (waitMs < 0). */
    static final class Step {
        final long waitMs;
        final boolean otherFormat;

        Step(long waitMs, boolean otherFormat) {
            this.waitMs = waitMs;
            this.otherFormat = otherFormat;
        }

        boolean givesUp() {
            return waitMs < 0;
        }
    }

    private static final long[] NEVER_PLAYED = {1500, 4000};
    private static final long[] PLAYED = {1500, 4000, 10_000, 20_000, 30_000};

    private int tries;
    private boolean played, switched;

    /** Another channel, or the family asked again. */
    void reset() {
        tries = 0;
        played = false;
        switched = false;
    }

    /** It has played steadily for a while: the tries come back. */
    void steady() {
        tries = 0;
        played = true;
    }

    Step next() {
        long[] waits = played ? PLAYED : NEVER_PLAYED;
        if (tries < waits.length) return new Step(waits[tries++], false);
        if (!played && !switched) {
            switched = true;
            tries = 0;
            return new Step(waits[tries++], true);
        }
        return new Step(-1, false);
    }
}
