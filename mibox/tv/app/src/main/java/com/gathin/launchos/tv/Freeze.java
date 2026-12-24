package com.gathin.launchos.tv;

/**
 * Tells a live picture that is stuck from one that plays: the provider can keep the connection open and send nothing,
 * and the player then waits without an error. Fed every couple of seconds. Pure, tested on the JVM.
 */
final class Freeze {
    /** Loading for this long without a picture, or "playing" for this long at the same place, is stuck. */
    static final long LOADING_MS = 15_000, STILL_MS = 8000;

    private long since = -1, position;
    private boolean wasLoading;

    void reset() {
        since = -1;
    }

    /** nowMs: a clock that never goes back; wanted: the player is asked to play (not paused by hand). */
    boolean stuck(long nowMs, boolean wanted, boolean loading, long positionMs) {
        if (!wanted) {
            since = -1;
            return false;
        }
        if (since < 0 || loading != wasLoading || (!loading && positionMs != position)) {
            since = nowMs;
            wasLoading = loading;
            position = positionMs;
            return false;
        }
        return nowMs - since >= (loading ? LOADING_MS : STILL_MS);
    }
}
