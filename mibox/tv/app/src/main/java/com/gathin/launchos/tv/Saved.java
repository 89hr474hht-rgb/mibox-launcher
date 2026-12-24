package com.gathin.launchos.tv;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The films and series added to Favoris with the star, on the box only and for this account. Each keeps what is needed
 * to show it before the panel's lists are read; {@link Access#remembered} still judges it. Channels have their own
 * star ({@link Channels}). Main thread only.
 */
final class Saved {
    private static final String PREFS = "titles";
    private static final int MAX = 300;
    private static int version;

    private final SharedPreferences prefs;
    private final Account account;
    private final String prefix;

    private Saved(Context c, Account a) {
        prefs = c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        account = a;
        prefix = AccountStore.key(a) + "|";
    }

    /** Null when no account is saved. */
    static Saved get(Context c) {
        Account a = AccountStore.load(c);
        return a == null ? null : new Saved(c, a);
    }

    static void forgetAll(Context c) {
        c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        version++;
    }

    static int version() {
        return version;
    }

    private String key(Item i) {
        return prefix + (i.kind == Item.Kind.SERIES ? "s:" : "m:") + i.id;
    }

    boolean has(Item i) {
        return prefs.contains(key(i));
    }

    /** Adds or takes away; true when it is now in Favoris. */
    boolean toggle(Item i) {
        boolean on = !has(i);
        SharedPreferences.Editor e = prefs.edit();
        if (on) {
            if (all().size() >= MAX) return false;
            e.putString(key(i), json(i, CatalogueDb.address(i.image, account), System.currentTimeMillis()).toString());
        } else {
            e.remove(key(i));
        }
        e.apply();
        version++;
        return on;
    }

    /** The latest added first. */
    List<Item> all() {
        List<Object[]> dated = new ArrayList<>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (!e.getKey().startsWith(prefix) || !(e.getValue() instanceof String)) continue;
            try {
                JSONObject o = new JSONObject((String) e.getValue());
                Item i = item(e.getKey().substring(prefix.length()), o);
                if (i != null) dated.add(new Object[]{o.optLong("at"), i});
            } catch (JSONException ignored) {
                // A line that cannot be read is left out.
            }
        }
        dated.sort((x, y) -> Long.compare((Long) y[0], (Long) x[0]));
        List<Item> out = new ArrayList<>();
        for (Object[] d : dated) out.add((Item) d[1]);
        return out;
    }

    /** Pure. */
    static JSONObject json(Item i, String image, long at) {
        try {
            return new JSONObject().put("name", i.name).put("image", image).put("ext", i.ext).put("cat", i.categoryId)
                    .put("adult", i.adult).put("at", at);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /** From its key ("m:12", "s:7") and what was kept. Pure. */
    static Item item(String key, JSONObject o) {
        if (key.length() < 3) return null;
        String id = key.substring(2);
        return key.startsWith("s:")
                ? Item.series(id, o.optString("name"), o.optString("image"), 0, o.optString("cat"), o.optBoolean("adult"))
                : Item.movie(id, o.optString("name"), o.optString("image"), o.optString("ext"), o.optString("cat"),
                o.optBoolean("adult"));
    }
}
