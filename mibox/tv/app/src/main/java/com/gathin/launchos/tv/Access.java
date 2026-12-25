package com.gathin.launchos.tv;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The one rule for what may be shown and played. Every screen takes its lists from here, never from {@link Library}
 * itself, and every start of a stream asks {@link #guarded} first, so a list or a way in that forgets the parental
 * code cannot exist on its own (AccessGuardTest reads the sources to keep it so).
 *
 * <p>While the parental code is asked for, the rule fails closed: what cannot be told apart from content for adults
 * (a group not known yet, a film kept in Reprendre by an old version) stays out of sight until the panel's lists are
 * read, or the code is given. A snapshot of the owner's choices, made again when one changes. Main thread only.
 */
final class Access {
    /** Whether a group is for adults. */
    enum Adult { NO, YES, UNKNOWN }

    /**
     * The rule. itemAdult: the panel or the channel's name marks the item itself; group: what is known of its group;
     * locked: a parental code is set and was not given; hideAdult: Réglages keeps groups for adults out of sight;
     * choice: the owner hid (true) or showed (false) that group by hand, null when they did neither.
     */
    static boolean hidden(boolean itemAdult, Adult group, boolean locked, boolean hideAdult, Boolean choice) {
        if (locked && needsCode(itemAdult, group)) return true;
        if (choice != null) return choice;
        return hideAdult && (itemAdult || group == Adult.YES);
    }

    /** Whether the parental code guards it, when there is one. */
    static boolean needsCode(boolean itemAdult, Adult group) {
        return itemAdult || group != Adult.NO;
    }

    private static Access cached;

    private final Groups groups;
    private final Set<String> hiddenChannels;
    private final boolean locked, hideAdult;
    private final int accountVersion, groupsVersion, channelsVersion;
    /** Per section: the categories the answers below were worked out for. */
    private final Map<Xtream.Section, Object> judgedFor = new EnumMap<>(Xtream.Section.class);
    private final Map<Xtream.Section, Map<String, Boolean>> judged = new EnumMap<>(Xtream.Section.class);
    /** Per section: a whole list, and what is left of it. */
    private final Map<Xtream.Section, List<Item>> allOf = new EnumMap<>(Xtream.Section.class);
    private final Map<Xtream.Section, List<Item>> allShown = new EnumMap<>(Xtream.Section.class);
    private final Map<Xtream.Section, List<Item>> recentOf = new EnumMap<>(Xtream.Section.class);
    private final Map<Xtream.Section, List<Item>> recentShown = new EnumMap<>(Xtream.Section.class);

    private Access(Context c) {
        groups = Groups.get(c);
        Channels channels = Channels.get(c);
        hiddenChannels = channels == null ? Collections.emptySet() : channels.hiddenIds();
        locked = Parental.locked(c);
        hideAdult = Options.hideAdult(c);
        accountVersion = AccountStore.version();
        groupsVersion = Groups.version();
        channelsVersion = Channels.version();
    }

    static Access of(Context c) {
        Access a = cached;
        if (a == null || a.accountVersion != AccountStore.version() || a.groupsVersion != Groups.version()
                || a.channelsVersion != Channels.version() || a.locked != Parental.locked(c)
                || a.hideAdult != Options.hideAdult(c)) {
            a = new Access(c.getApplicationContext());
            cached = a;
        }
        return a;
    }

    static Xtream.Section section(Item.Kind kind) {
        return kind == Item.Kind.LIVE ? Xtream.Section.LIVE
                : kind == Item.Kind.MOVIE ? Xtream.Section.MOVIES : Xtream.Section.SERIES;
    }

    // ---- lists ----

    /** Every item that may be shown, or null when only some categories could be read (or nothing yet). */
    List<Item> all(Xtream.Section s) {
        List<Item> list = Library.of(s).all();
        if (list == null) return null;
        if (allOf.get(s) != list) {
            allShown.put(s, shown(list));
            allOf.put(s, list);
        }
        return allShown.get(s);
    }

    /**
     * A whole section and what may be shown of it, judged group by group on the main thread, so that going through a
     * long list can be done on another one.
     */
    static final class Shown {
        private final List<Item> list;
        /** The groups kept out: for ordinary items, and for those marked for adults. */
        private final Set<String> plain, adult;
        private final Set<String> channels;

        Shown(List<Item> list, Set<String> plain, Set<String> adult, Set<String> channels) {
            this.list = list;
            this.plain = plain;
            this.adult = adult;
            this.channels = channels;
        }

        /** Any thread. */
        List<Item> items() {
            List<Item> out = new ArrayList<>(list.size());
            for (Item i : list) {
                if ((i.adult ? adult : plain).contains(i.categoryId)) continue;
                if (i.kind != Item.Kind.LIVE || !channels.contains(i.id)) out.add(i);
            }
            return out;
        }
    }

    /** The section as it is now, to go through on another thread; null when only some categories could be read. */
    Shown snapshot(Xtream.Section s) {
        Library lib = Library.of(s);
        List<Item> list = lib.all();
        if (list == null) return null;
        Set<String> plain = new java.util.HashSet<>(), adult = new java.util.HashSet<>();
        for (String id : lib.groupIds()) {
            if (hiddenIn(s, id, false, true)) plain.add(id);
            if (hiddenIn(s, id, true, true)) adult.add(id);
        }
        return new Shown(list, plain, adult, hiddenChannels);
    }

    /** Every item read so far that may be shown: the whole list, or the categories read one by one. */
    List<Item> known(Xtream.Section s) {
        List<Item> all = all(s);
        if (all != null) return all;
        Library lib = Library.of(s);
        List<Item> out = new ArrayList<>();
        if (lib.categories() != null) {
            for (Xtream.Category c : lib.categories()) {
                List<Item> l = lib.items(c.id);
                if (l != null) for (Item i : l) if (shown(i)) out.add(i);
            }
        }
        return out;
    }

    /** A category's items that may be shown, or null when it was not read yet. */
    List<Item> items(Xtream.Section s, String categoryId) {
        List<Item> l = Library.of(s).items(categoryId);
        return l == null ? null : shown(l);
    }

    /** The newest items that may be shown, newest first. */
    List<Item> recent(Xtream.Section s) {
        List<Item> newest = Library.of(s).recent();
        if (recentOf.get(s) != newest) {
            List<Item> left = shown(newest);
            // Some of the newest are kept out: the next ones take their place.
            if (left != newest) left = Library.newest(known(s));
            recentShown.put(s, left);
            recentOf.put(s, newest);
        }
        return recentShown.get(s);
    }

    /** A category that may be shown among the groups. */
    boolean shown(Xtream.Section s, Xtream.Category c) {
        return groups == null || !groups.hidden(s, c.id);
    }

    /** The same list when nothing in it is kept out. */
    private List<Item> shown(List<Item> list) {
        List<Item> out = null;
        for (int n = 0; n < list.size(); n++) {
            Item i = list.get(n);
            boolean ok = shown(i);
            if (!ok && out == null) out = new ArrayList<>(list.subList(0, n));
            else if (ok && out != null) out.add(i);
        }
        return out == null ? list : out;
    }

    // ---- single items ----

    /** An item of the panel's lists that may be shown. */
    boolean shown(Item i) {
        if (i.kind == Item.Kind.LIVE && hiddenChannels.contains(i.id)) return false;
        return !hiddenIn(section(i.kind), i.categoryId, i.adult, true);
    }

    /** The panel's item with this id when it may be shown, else null. */
    Item find(Xtream.Section s, String id) {
        Item i = id == null ? null : Library.of(s).find(id);
        return i != null && shown(i) ? i : null;
    }

    /**
     * A channel, a film or a series remembered from before (Favoris, Reprendre, the last channel): the panel's own
     * when it is in the lists, else as it was kept; null when it may not be shown.
     */
    Item remembered(Item stored) {
        Item listed = Library.of(section(stored.kind)).find(stored.id);
        if (listed != null) return shown(listed) ? listed : null;
        if (stored.kind == Item.Kind.LIVE && hiddenChannels.contains(stored.id)) return null;
        return hiddenIn(section(stored.kind), stored.categoryId, stored.adult, false) ? null : stored;
    }

    List<Item> remembered(List<Item> stored) {
        List<Item> out = new ArrayList<>();
        for (Item i : stored) {
            Item known = remembered(i);
            if (known != null) out.add(known);
        }
        return out;
    }

    /**
     * Whether playing it needs the parental code first. Asked again by the players themselves, whatever screen,
     * shortcut or other app started them. An episode is judged by its series: ask with the series.
     */
    boolean guarded(Item i) {
        if (!locked) return false;
        Item listed = i.kind == Item.Kind.EPISODE ? null : Library.of(section(i.kind)).find(i.id);
        Item x = listed != null ? listed : i;
        return needsCode(x.adult, group(section(x.kind), x.categoryId, listed != null));
    }

    private Adult group(Xtream.Section s, String categoryId, boolean listed) {
        // The panel put it in no group: there is nothing to hold against it but its own mark.
        if (listed && (categoryId == null || categoryId.isEmpty())) return Adult.NO;
        return groups == null ? Adult.UNKNOWN : groups.adult(s, categoryId);
    }

    /** Whether an item of that group is hidden; worked out once per group. */
    private boolean hiddenIn(Xtream.Section s, String categoryId, boolean adult, boolean listed) {
        Object from = Library.of(s).categories();
        Map<String, Boolean> known = judged.get(s);
        if (known == null || judgedFor.get(s) != from) {
            known = new HashMap<>();
            judged.put(s, known);
            judgedFor.put(s, from);
        }
        String id = categoryId == null ? "" : categoryId;
        String k = (adult ? "a" : "-") + (listed ? "l" : "-") + id;
        Boolean hidden = known.get(k);
        if (hidden == null) {
            hidden = hidden(adult, group(s, id, listed), locked, hideAdult,
                    groups == null || id.isEmpty() ? null : groups.choice(s, id));
            known.put(k, hidden);
        }
        return hidden;
    }
}
