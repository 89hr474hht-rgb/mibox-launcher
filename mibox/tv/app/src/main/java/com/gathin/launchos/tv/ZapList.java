package com.gathin.launchos.tv;

import java.util.ArrayList;
import java.util.List;

/**
 * The list Up and Down go through for a channel started from elsewhere than a list (Accueil, Recherche, the guide, the
 * start channel): the channels in the order TV shows them, with that channel in its place. Pure, tested on the JVM.
 */
final class ZapList {
    final List<Item> channels;
    final int index;

    private ZapList(List<Item> channels, int index) {
        this.channels = channels;
        this.index = index;
    }

    /**
     * shown: the channels as TV lists them (arranged, doubles merged or not). A wanted version that was merged away
     * takes the place of the one kept: the channel plays in the quality asked for, and its neighbours are the same.
     * A channel that is not in the list at all plays alone.
     */
    static ZapList of(List<Item> shown, Item wanted) {
        int at = -1;
        for (int i = 0; i < shown.size(); i++) {
            Item x = shown.get(i);
            if (x.id.equals(wanted.id)) return new ZapList(shown, i);
            if (at < 0 && !wanted.key.isEmpty() && x.key.equals(wanted.key)) at = i;
        }
        List<Item> out = new ArrayList<>();
        if (at < 0) {
            out.add(wanted);
            return new ZapList(out, 0);
        }
        out.addAll(shown);
        out.set(at, wanted);
        return new ZapList(out, at);
    }
}
