package com.gathin.launchos.tv;

import android.view.KeyEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Which presses of the remote a screen may act on. These made keys act where nobody meant them to:
 * <ul>
 *   <li>a press begun on another screen (its repeats and its release arrive on the one that just opened);</li>
 *   <li>the repeats queued while a slow frame held the thread, which run on after the arrow was let go;</li>
 *   <li>OK pressed again while the screen it asked for is still opening, which opened it twice;</li>
 *   <li>one Left too many at the start of a row, which opened the rail.</li>
 * </ul>
 * One per screen, times in uptime milliseconds, no Android state: tested on the JVM. Main thread only.
 */
final class KeyGuard {
    /** A repeat older than this waited behind a slow frame: the arrow may be up since. */
    static final long STALE_MS = 250;
    /** After opening something, how long another opening is taken for the same press. */
    static final long TWICE_MS = 900;
    /** A Left this close to the one before was meant for the row, not for the rail. */
    static final long EDGE_MS = 350;
    /** An arrow pressed this soon after the channel filled the screen was meant for the list. */
    static final long SETTLE_MS = 400;

    private final Set<Integer> down = new HashSet<>();
    private final Map<Integer, Long> last = new HashMap<>();
    private boolean deliberate = true;
    private int presses;
    private long opened = -TWICE_MS;

    /** Whether this key is one of those that move around or choose; the others (volume, media…) are never held back. */
    static boolean moves(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BACK:
                return true;
            default:
                return false;
        }
    }

    /** True for an event to drop. at: when the key moved; now: when it is handled. */
    boolean drop(boolean press, int key, int repeat, long at, long now) {
        if (press && repeat == 0) presses++;
        if (!moves(key)) return false;
        if (press && repeat == 0) {
            Long before = last.put(key, at);
            deliberate = before == null || at - before >= EDGE_MS;
            down.add(key);
            return false;
        }
        if (!down.contains(key)) return true;
        if (press) {
            deliberate = false;
            // Back steps out one level per press: held, it would go on out of the app.
            return key == KeyEvent.KEYCODE_BACK || now - at > STALE_MS;
        }
        down.remove(key);
        return false;
    }

    /** A press used up (it ended the opening): its repeats and its release do nothing more. */
    void forget(int key) {
        down.remove(key);
    }

    /** How many presses there were: whoever waits for a slow list can tell the remote was used meanwhile. */
    int presses() {
        return presses;
    }

    /** The last press stood alone: neither held down nor the end of a quick series. */
    boolean deliberate() {
        return deliberate;
    }

    /** Asked before opening a screen: false for the second OK of the same press. */
    boolean open(long now) {
        if (now - opened < TWICE_MS) return false;
        opened = now;
        return true;
    }

    /** What was to open did not (no app for it): the next press may try again. */
    void openFailed() {
        opened = -TWICE_MS;
    }

    /** The screen is in front again: whatever it opened is over, and so are the keys it saw go down before. */
    void back() {
        opened = -TWICE_MS;
        down.clear();
    }

    /** A press made once the screen had settled: from is when it was pressed, since is when the screen changed. */
    static boolean settled(long from, long since) {
        return from - since >= SETTLE_MS;
    }
}
