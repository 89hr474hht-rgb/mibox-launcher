package com.gathin.launchos.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * The owner's changes to the panel's groups (categories): a new name, hidden, or pinned to the top. Kept on the box
 * for this account only. Groups are shown pinned first (in the order they were pinned), then in the order chosen in
 * Réglages (smart, A to Z, or the panel's).
 */
final class Groups {
    private static final String PREFS = "groups";
    private static int version;

    private final SharedPreferences prefs;
    private final String account;
    private final Context context;

    private Groups(Context c, String account) {
        context = c.getApplicationContext();
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.account = account;
    }

    /** Null when no account is saved. */
    static Groups get(Context c) {
        Account a = AccountStore.load(c);
        return a == null ? null : new Groups(c, AccountStore.key(a));
    }

    Context context() {
        return context;
    }

    /** Forgets every renamed, hidden or pinned group, for every account (the account was deleted). */
    static void forgetAll(Context c) {
        c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        c.getApplicationContext().getSharedPreferences(ADULT_PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        safeFrom.clear();
        version++;
    }

    /** Changes after every edit, so pages know to show the groups again. */
    static int version() {
        return version;
    }

    /** Something that changes how groups and their channels are shown, outside the groups themselves. */
    static void touch() {
        version++;
    }

    private String key(Xtream.Section s, String id, String what) {
        return account + "|" + s.name() + "|" + id + "|" + what;
    }

    /** The name to show: the owner's, or the panel's without its decorations. */
    String name(Xtream.Section s, Xtream.Category c) {
        String custom = prefs.getString(key(s, c.id, "n"), null);
        return custom != null ? custom : panelName(s, c);
    }

    /** The panel's name, tidied: no shared "FR |" prefix, no stars, no capitals. */
    static String panelName(Xtream.Section s, Xtream.Category c) {
        return Names.group(c.name, Library.of(s).groupPrefix());
    }

    boolean renamed(Xtream.Section s, String id) {
        return prefs.contains(key(s, id, "n"));
    }

    /** Hidden by the owner, or a group for adults that Réglages or the parental code keep out of sight. */
    boolean hidden(Xtream.Section s, String id) {
        return Access.hidden(false, adult(s, id), Parental.locked(context), Options.hideAdult(context), choice(s, id));
    }

    /** What the owner chose for this group: hidden, shown, or null when nothing was chosen. */
    Boolean choice(Xtream.Section s, String id) {
        String k = key(s, id, "h");
        return prefs.contains(k) ? (Boolean) prefs.getBoolean(k, false) : null;
    }

    /** A group for adults, or one that cannot be told apart from those. */
    boolean forAdults(Xtream.Section s, String id) {
        return adult(s, id) != Access.Adult.NO;
    }

    /** Hidden only because it is for adults. */
    boolean hiddenAsAdult(Xtream.Section s, String id) {
        return choice(s, id) == null && Options.hideAdult(context) && adult(s, id) == Access.Adult.YES;
    }

    /**
     * The groups known not to be for adults, per account and section, kept on the box: a channel or a film remembered
     * from before can then be judged before the panel's lists are read (the start channel, Reprendre).
     */
    private static final String ADULT_PREFS = "groups_adult";
    /** Per section: what {@link #safeIds} was made from (the categories list, or the account's key), and the ids. */
    private static final java.util.Map<Xtream.Section, Object> safeFrom = new java.util.EnumMap<>(Xtream.Section.class);
    private static final java.util.Map<Xtream.Section, java.util.Set<String>> safeIds =
            new java.util.EnumMap<>(Xtream.Section.class);

    /** Whether a group is for adults, from the panel's own name for it; UNKNOWN when the group is not known. */
    Access.Adult adult(Xtream.Section s, String id) {
        java.util.List<Xtream.Category> cats = Library.of(s).categories();
        if (id == null || id.isEmpty()) return Access.Adult.UNKNOWN;
        Object from = safeFrom.get(s);
        if (cats != null ? from != cats : !account.equals(from)) {
            SharedPreferences kept = context.getSharedPreferences(ADULT_PREFS, Context.MODE_PRIVATE);
            String k = account + "|" + s.name();
            java.util.Set<String> safe;
            if (cats != null) {
                safe = safe(cats);
                kept.edit().putStringSet(k, safe).apply();
            } else {
                safe = kept.getStringSet(k, java.util.Collections.emptySet());
            }
            safeFrom.put(s, cats != null ? cats : account);
            safeIds.put(s, safe);
        }
        if (safeIds.get(s).contains(id)) return Access.Adult.NO;
        if (cats != null) for (Xtream.Category c : cats) if (c.id.equals(id)) return Access.Adult.YES;
        return Access.Adult.UNKNOWN;
    }

    /** The same groups as kept on the box, for the home screen's questions. Any thread. */
    static java.util.Set<String> keptSafe(Context c, String account, Xtream.Section s) {
        return c.getApplicationContext().getSharedPreferences(ADULT_PREFS, Context.MODE_PRIVATE)
                .getStringSet(account + "|" + s.name(), java.util.Collections.emptySet());
    }

    /** The ids of the groups whose name does not say they are for adults. */
    static java.util.Set<String> safe(List<Xtream.Category> cats) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Xtream.Category c : cats) if (!Smart.adult(c.name)) ids.add(c.id);
        // The same id twice under two names: one name for adults is enough.
        for (Xtream.Category c : cats) if (Smart.adult(c.name)) ids.remove(c.id);
        return ids;
    }

    boolean pinned(Xtream.Section s, String id) {
        return prefs.getLong(key(s, id, "p"), 0) > 0;
    }

    /** A blank name gives the panel's name back. */
    void rename(Xtream.Section s, String id, String name) {
        String n = name == null ? "" : name.trim();
        SharedPreferences.Editor e = prefs.edit();
        if (n.isEmpty()) e.remove(key(s, id, "n"));
        else e.putString(key(s, id, "n"), n);
        e.apply();
        version++;
    }

    /** A group for adults that the owner shows keeps a "not hidden" mark, so it stays shown. */
    void setHidden(Xtream.Section s, String id, boolean hidden) {
        SharedPreferences.Editor e = prefs.edit();
        if (hidden) e.putBoolean(key(s, id, "h"), true);
        else if (adult(s, id) == Access.Adult.YES) e.putBoolean(key(s, id, "h"), false);
        else e.remove(key(s, id, "h"));
        e.apply();
        version++;
    }

    void setPinned(Xtream.Section s, String id, boolean pinned) {
        SharedPreferences.Editor e = prefs.edit();
        if (pinned) e.putLong(key(s, id, "p"), System.currentTimeMillis());
        else e.remove(key(s, id, "p"));
        e.apply();
        version++;
    }

    /** Back to the panel's groups for this section: names, hidden and pinned. */
    void reset(Xtream.Section s) {
        String prefix = account + "|" + s.name() + "|";
        SharedPreferences.Editor e = prefs.edit();
        for (String k : prefs.getAll().keySet()) if (k.startsWith(prefix)) e.remove(k);
        e.apply();
        version++;
    }

    /**
     * The groups in the order they are shown, hidden ones left out unless asked for. Those the parental code guards
     * are left out either way while it is asked for: their names are part of what it hides.
     */
    List<Xtream.Category> ordered(Xtream.Section s, List<Xtream.Category> cats, boolean withHidden) {
        List<Xtream.Category> shown = new ArrayList<>();
        boolean locked = Parental.locked(context);
        for (Xtream.Category c : cats) {
            if (withHidden ? !(locked && Access.needsCode(false, adult(s, c.id))) : !hidden(s, c.id)) shown.add(c);
        }
        return Smart.orderGroups(shown, Options.groupOrder(context), c -> name(s, c),
                c -> prefs.getLong(key(s, c.id, "p"), 0));
    }

    /** Pinned first by when they were pinned, then A to Z (accents, case and numbering ignored). */
    static List<Xtream.Category> order(List<Xtream.Category> cats, Function<Xtream.Category, String> name,
                                       ToLongFunction<Xtream.Category> pinnedAt) {
        List<Xtream.Category> out = new ArrayList<>(cats);
        java.util.Map<Xtream.Category, String> keys = new java.util.HashMap<>();
        for (Xtream.Category c : out) keys.put(c, Names.groupKey(name.apply(c)));
        out.sort((a, b) -> {
            long pa = pinnedAt.applyAsLong(a), pb = pinnedAt.applyAsLong(b);
            if ((pa > 0) != (pb > 0)) return pa > 0 ? -1 : 1;
            if (pa > 0) return Long.compare(pa, pb);
            int k = keys.get(a).compareTo(keys.get(b));
            return k != 0 ? k : name.apply(a).compareTo(name.apply(b));
        });
        return out;
    }
}
