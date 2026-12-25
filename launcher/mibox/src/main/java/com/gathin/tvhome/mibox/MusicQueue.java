package com.gathin.tvhome.mibox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * What plays, and what comes after it: the tracks in their own order or shuffled, with repeat. Plain Java, so that it is
 * tested without a box. A track stands in it once: asked for again, it moves.
 */
final class MusicQueue<T> {
    static final int OFF = 0, ALL = 1, ONE = 2;

    private final Random chance;
    /** The order given, kept for when shuffle goes off. */
    private final List<T> natural = new ArrayList<>();
    private final List<T> order = new ArrayList<>();
    private int at = -1, repeat;
    private boolean shuffle;

    MusicQueue(Random chance) {
        this.chance = chance;
    }

    /** New tracks, starting at one of them; shuffled, the others follow it in any order. */
    void set(List<T> tracks, int start) {
        natural.clear();
        natural.addAll(tracks);
        order.clear();
        order.addAll(tracks);
        at = tracks.isEmpty() ? -1 : Math.max(0, Math.min(tracks.size() - 1, start));
        if (shuffle) mix();
    }

    T now() {
        return at < 0 ? null : order.get(at);
    }

    int size() {
        return order.size();
    }

    int place() {
        return at;
    }

    /** What is still to come, in order; with everything repeated, the queue starts over after it. */
    List<T> coming() {
        return at < 0 ? Collections.emptyList() : new ArrayList<>(order.subList(at + 1, order.size()));
    }

    boolean hasNext() {
        return at >= 0 && (at + 1 < order.size() || repeat == ALL);
    }

    /** One track on or back, asked for with the remote. False at either end: nothing moved. */
    boolean step(int way) {
        if (at < 0) return false;
        int to = at + way;
        if (to < 0 || to >= order.size()) {
            if (repeat != ALL) return false;
            to = way > 0 ? 0 : order.size() - 1;
        }
        at = to;
        return true;
    }

    /** The track is over. True when another one, or the same again, is to be played. */
    boolean over() {
        return at >= 0 && (repeat == ONE || step(1));
    }

    /** Goes to a track of the queue. */
    boolean go(T t) {
        int i = order.indexOf(t);
        if (i < 0) return false;
        at = i;
        return true;
    }

    /** Right after the one playing. */
    void next(T t) {
        put(t, at + 1);
    }

    /** At the very end. */
    void last(T t) {
        put(t, order.size());
    }

    private void put(T t, int to) {
        if (at < 0 || t.equals(now())) return;
        int was = order.indexOf(t);
        if (was >= 0) {
            order.remove(was);
            if (was < at) at--;
            if (was < to) to--;
        }
        order.add(to, t);
        if (!shuffle) {
            natural.clear();
            natural.addAll(order);
        } else if (!natural.contains(t)) {
            natural.add(natural.indexOf(now()) + 1, t);
        }
    }

    boolean shuffled() {
        return shuffle;
    }

    void shuffle(boolean on) {
        if (shuffle == on) return;
        shuffle = on;
        if (at < 0) return;
        if (on) {
            mix();
        } else {
            T now = now();
            order.clear();
            order.addAll(natural);
            at = order.indexOf(now);
        }
    }

    private void mix() {
        if (at < 0) return;
        T now = order.remove(at);
        Collections.shuffle(order, chance);
        order.add(0, now);
        at = 0;
    }

    int repeat() {
        return repeat;
    }

    void repeat(int mode) {
        repeat = mode;
    }

    /** The folder was read again: tracks gone leave the queue, new ones join it, the one playing stays. */
    void refresh(List<T> fresh) {
        T now = now();
        if (now == null || !fresh.contains(now)) return;
        if (!shuffle) {
            natural.clear();
            natural.addAll(fresh);
            order.clear();
            order.addAll(fresh);
        } else {
            order.retainAll(fresh);
            for (T t : fresh) if (!order.contains(t)) order.add(t);
            natural.clear();
            natural.addAll(fresh);
        }
        at = order.indexOf(now);
    }
}
